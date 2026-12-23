import { setTimeout as sleep } from 'node:timers/promises';
import { geminiRateLimit } from '../errors.js';
import { log } from '../log.js';
import { clamp } from '../util.js';

const FALLBACK_MODELS = [
  'gemini-3.5-flash-lite',
  'gemini-3.1-flash-lite',
  'gemini-3.1-flash-lite-preview',
  'gemini-flash-lite-latest',
  'gemini-3.7-flash',
  'gemini-3.5-flash',
  'gemini-flash-latest',
  'gemini-3.6-flash',
];
const LAST_RESORT_MODEL = 'gemini-2.5-flash';
const REQUEST_TIMEOUT_MS = 75_000;
const DEFAULT_RETRY_SECONDS = 60;

function modelsToTry(configured) {
  const models =
    configured === LAST_RESORT_MODEL ? [...FALLBACK_MODELS, configured] : [configured, ...FALLBACK_MODELS];
  return [...new Set(models.filter(Boolean))];
}

function retrySeconds(response, body) {
  const seconds =
    Number.parseInt(response.headers.get('retry-after'), 10) || Number(/retry.*?(\d+)/i.exec(body)?.[1]);
  return clamp(seconds || DEFAULT_RETRY_SECONDS, 15, 86_400);
}

const stripCodeFence = (text) =>
  text
    .trim()
    .replace(/^```(?:json)?/, '')
    .replace(/```$/, '')
    .trim();

export class GeminiClient {
  constructor({ geminiApiKey, geminiModel, geminiBaseUrl }) {
    this.apiKey = geminiApiKey;
    this.baseUrl = geminiBaseUrl;
    this.models = modelsToTry(geminiModel);
  }

  get isConfigured() {
    return this.apiKey !== '';
  }

  /**
   * Asks each model in turn until one answers and returns its raw JSON text. Returns null when none
   * did, or throws the rate-limit error when a quota was the reason.
   */
  async generateJson(prompt, { useThinking = false, temperature = 0.65 } = {}) {
    let rateLimit = null;
    for (const model of this.models) {
      try {
        const response = await this.#request(model, prompt, { useThinking, temperature });
        if (response.ok) {
          const answer = await response.json();
          const text = answer.candidates?.[0]?.content?.parts?.[0]?.text?.trim();
          if (text) return stripCodeFence(text);
          log.warn(`Gemini model ${model} returned no text; trying the next model.`);
          continue;
        }

        const body = await response.text();
        log.warn(
          `Gemini model ${model} returned ${response.status}; trying the next model. ${body.slice(0, 160)}`,
        );
        if (response.status === 429 || body.includes('RESOURCE_EXHAUSTED')) {
          rateLimit = geminiRateLimit(retrySeconds(response, body));
        }
        if (response.status === 503) await sleep(1200);
      } catch (error) {
        log.warn(`Gemini request failed on ${model}: ${error.message}`);
      }
    }
    if (rateLimit) throw rateLimit;
    return null;
  }

  async #request(model, prompt, { useThinking, temperature }) {
    const send = (thinkingConfig) =>
      fetch(`${this.baseUrl}/v1beta/models/${model}:generateContent`, {
        method: 'POST',
        headers: { 'x-goog-api-key': this.apiKey, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          generationConfig: { temperature, responseMimeType: 'application/json', thinkingConfig },
        }),
        signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
      });

    if (model.includes('lite')) return send();
    const response = await send({ thinkingBudget: useThinking ? 1024 : 0 });
    if (response.status !== 400) return response;
    await response.body?.cancel();
    return send();
  }
}
