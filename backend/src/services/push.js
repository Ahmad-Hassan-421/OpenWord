import jwt from 'jsonwebtoken';
import { log } from '../log.js';

const SCOPE = 'https://www.googleapis.com/auth/firebase.messaging';

export const NOTIFICATION_CHANNELS = {
  STREAKS: 'openword_streaks',
  UPDATES: 'openword_updates',
  SECURITY: 'openword_security',
  COMMUNITY: 'openword_community',
};

/** Sends notifications through the FCM HTTP v1 API with a service-account key. */
export class PushService {
  #account = null;
  #token = null;
  #tokenExpiresAt = 0;

  constructor(config, db) {
    this.db = db;
    if (!config.firebaseServiceAccountBase64) {
      log.warn('FIREBASE_SERVICE_ACCOUNT_BASE64 is not set; push notifications are disabled.');
      return;
    }
    try {
      const account = JSON.parse(Buffer.from(config.firebaseServiceAccountBase64, 'base64').toString('utf8'));
      if (!account.client_email || !account.private_key || !account.project_id) {
        throw new Error('the service account JSON is incomplete');
      }
      this.#account = account;
    } catch (error) {
      log.error(`Push notifications are disabled: ${error.message}`);
    }
  }

  isReady() {
    return this.#account !== null;
  }

  async sendToUser(userId, title, body, { channelId = NOTIFICATION_CHANNELS.UPDATES, route = '' } = {}) {
    if (!this.isReady()) return false;
    const user = await this.db.one('SELECT fcm_token FROM users WHERE id = $1', [userId]);
    if (!user?.fcm_token?.trim()) return false;
    try {
      const response = await fetch(
        `https://fcm.googleapis.com/v1/projects/${this.#account.project_id}/messages:send`,
        {
          method: 'POST',
          headers: {
            Authorization: `Bearer ${await this.#accessToken()}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({
            message: {
              token: user.fcm_token,
              notification: { title, body },
              data: { channelId, ...(route ? { route } : {}) },
              android: { notification: { channel_id: channelId } },
            },
          }),
          signal: AbortSignal.timeout(20_000),
        },
      );
      if (!response.ok) throw new Error(`FCM returned ${response.status}`);
      return true;
    } catch (error) {
      log.warn(`Failed to deliver a push notification: ${error.message}`);
      return false;
    }
  }

  async #accessToken() {
    if (this.#token && Date.now() < this.#tokenExpiresAt) return this.#token;
    const { client_email: issuer, private_key: key, token_uri: audience } = this.#account;
    const assertion = jwt.sign({ scope: SCOPE }, key, {
      algorithm: 'RS256',
      issuer,
      audience,
      expiresIn: '1h',
    });
    const response = await fetch(audience, {
      method: 'POST',
      body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
      signal: AbortSignal.timeout(20_000),
    });
    if (!response.ok) throw new Error(`Google token endpoint returned ${response.status}`);
    const token = await response.json();
    this.#token = token.access_token;
    this.#tokenExpiresAt = Date.now() + (token.expires_in - 60) * 1000;
    return this.#token;
  }
}
