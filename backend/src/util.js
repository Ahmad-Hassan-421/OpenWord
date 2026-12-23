/** Runs work that the response must not wait for; failures are the task's own to log. */
export const inBackground = (task, onError) => {
  Promise.resolve().then(task).catch(onError);
};

export const isBlank = (value) => value == null || String(value).trim() === '';

export const capitalize = (text) => text.charAt(0).toUpperCase() + text.slice(1);

export const clamp = (value, min, max) => Math.min(Math.max(value, min), max);
