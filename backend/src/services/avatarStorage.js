import { createHash } from 'node:crypto';
import { AwsClient } from 'aws4fetch';
import { badRequest } from '../errors.js';
import { log } from '../log.js';

export const MAX_AVATAR_BYTES = 2 * 1024 * 1024;
const ALLOWED_MIME = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
  'application/octet-stream',
]);
const PNG_MAGIC = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
const JPEG_MAGIC = Buffer.from([0xff, 0xd8, 0xff]);

/** Goes by the file's first bytes, since the declared type is up to the client. */
export function detectImageFormat(bytes) {
  if (bytes.subarray(0, 3).equals(JPEG_MAGIC)) return { mime: 'image/jpeg', ext: 'jpg' };
  if (bytes.subarray(0, 8).equals(PNG_MAGIC)) return { mime: 'image/png', ext: 'png' };
  if (bytes.toString('latin1', 0, 4) === 'RIFF' && bytes.toString('latin1', 8, 12) === 'WEBP') {
    return { mime: 'image/webp', ext: 'webp' };
  }
  return null;
}

export class AvatarStorage {
  #client = null;

  constructor(config) {
    this.baseUrl = `${config.awsEndpointUrlS3}/${config.avatarBucketName}`;
    if (config.isObjectStorageConfigured) {
      this.#client = new AwsClient({
        accessKeyId: config.awsAccessKeyId,
        secretAccessKey: config.awsSecretAccessKey,
        region: config.awsRegion,
        service: 's3',
        retries: 2,
      });
    } else {
      log.warn('Object storage (AWS_*) is not configured; avatar uploads are disabled.');
    }
  }

  async upload(userId, bytes, declaredContentType) {
    if (!this.#client) {
      throw badRequest('STORAGE_UNCONFIGURED', 'Object storage is not configured on the server.');
    }
    if (bytes.length === 0) throw badRequest('EMPTY_FILE', 'Uploaded avatar file is empty.');
    if (bytes.length > MAX_AVATAR_BYTES) {
      throw badRequest('AVATAR_TOO_LARGE', 'Avatar image exceeds maximum size of 2 MB.');
    }
    const format = detectImageFormat(bytes);
    if (!format) {
      throw badRequest(
        'INVALID_IMAGE_TYPE',
        'Unsupported image format. Please upload a valid JPEG, PNG, or WebP image.',
      );
    }
    const declared = (declaredContentType ?? '').split(';')[0].trim().toLowerCase();
    if (declared && !ALLOWED_MIME.has(declared)) {
      throw badRequest('INVALID_IMAGE_MIME', `Unsupported image MIME type: ${declared}`);
    }

    const sha256 = createHash('sha256').update(bytes).digest('hex');
    const objectKey = `avatars/${userId}/avatar_${Date.now()}_${sha256.slice(0, 8)}.${format.ext}`;
    const publicUrl = `${this.baseUrl}/${objectKey}`;
    const response = await this.#client.fetch(publicUrl, {
      method: 'PUT',
      headers: {
        'Content-Type': format.mime,
        'Cache-Control': 'public, max-age=31536000, immutable',
        'X-Checksum-Sha256': sha256,
      },
      body: bytes,
    });
    if (!response.ok) throw new Error(`Avatar upload failed with storage status ${response.status}.`);
    return { objectKey, publicUrl, sha256 };
  }

  async deleteQuietly(objectKey) {
    const key = objectKey?.trim();
    if (!key || !this.#client) return;
    try {
      const response = await this.#client.fetch(`${this.baseUrl}/${key}`, { method: 'DELETE' });
      if (!response.ok && response.status !== 404) throw new Error(`storage status ${response.status}`);
    } catch (error) {
      log.warn(`Failed to delete avatar object ${key}: ${error.message}`);
    }
  }
}
