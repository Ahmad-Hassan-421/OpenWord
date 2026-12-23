const REPO = 'Ahmad-Hassan-421/OpenWord';
const REPO_URL = `https://github.com/${REPO}`;
const RELEASES_URL = `${REPO_URL}/releases`;
const CACHE_MS = 5 * 60_000;

const request = (url, options = {}) =>
  fetch(url, {
    ...options,
    headers: { 'User-Agent': 'OpenWord-Update-Checker', ...options.headers },
    signal: AbortSignal.timeout(15_000),
  });

const versionOf = (tag) => tag.trim().replace(/^v/i, '') || '1.0.0';

const noRelease = (releaseTitle, releaseNotes) => ({
  hasRelease: false,
  latestVersion: '1.0.0',
  releaseTitle,
  releaseNotes,
  apkDownloadUrl: null,
  apkFileName: null,
  apkSizeBytes: 0,
  publishedAt: null,
  releasePageUrl: RELEASES_URL,
});

function fromApi(release) {
  const tag = release.tag_name ?? '';
  const apk = release.assets?.find((it) => it.name.toLowerCase().endsWith('.apk'));
  return {
    hasRelease: true,
    latestVersion: versionOf(tag),
    releaseTitle: release.name || tag,
    releaseNotes: release.body || 'OpenWord Android update available.',
    apkDownloadUrl: apk?.browser_download_url ?? null,
    apkFileName: apk?.name ?? null,
    apkSizeBytes: apk?.size ?? 0,
    publishedAt: release.published_at || null,
    releasePageUrl: release.html_url || RELEASES_URL,
  };
}

/** GitHub limits API calls per address, which shared hosts use up, but the website still redirects. */
async function fromWebsite() {
  const redirect = await request(`${RELEASES_URL}/latest`, { method: 'HEAD', redirect: 'manual' });
  const tag = /\/releases\/tag\/([^?]+)/.exec(redirect.headers.get('location') ?? '')?.[1];
  if (!tag) {
    return noRelease(
      'No published GitHub release yet',
      'Push a tag or trigger the GitHub Actions Android Release workflow to publish an APK update.',
    );
  }

  const assets = await request(`${RELEASES_URL}/expanded_assets/${tag}`)
    .then((response) => response.text())
    .catch(() => '');
  const path =
    new RegExp(`href="(/${REPO}/releases/download/[^"]+\\.apk)"`).exec(assets)?.[1] ??
    `/${REPO}/releases/download/${tag}/OpenWord-${tag}.apk`;
  return {
    hasRelease: true,
    latestVersion: versionOf(tag),
    releaseTitle: `OpenWord ${tag}`,
    releaseNotes: `OpenWord Android release (${tag}). Download directly from Settings -> App Updates inside OpenWord.`,
    apkDownloadUrl: `https://github.com${path}`,
    apkFileName: path.split('/').at(-1),
    apkSizeBytes: 0,
    publishedAt: null,
    releasePageUrl: `${RELEASES_URL}/tag/${tag}`,
  };
}

async function fetchLatest() {
  try {
    const response = await request(`https://api.github.com/repos/${REPO}/releases/latest`, {
      headers: { Accept: 'application/vnd.github+json' },
    });
    return response.ok ? fromApi(await response.json()) : await fromWebsite();
  } catch (error) {
    return noRelease('Unable to check GitHub Releases', error.message || 'Network check failed.');
  }
}

export function createReleaseChecker() {
  let cached = null;
  let cachedAt = 0;
  return async () => {
    if (cached && Date.now() - cachedAt < CACHE_MS) return cached;
    const release = await fetchLatest();
    if (release.hasRelease) {
      cached = release;
      cachedAt = Date.now();
    }
    return release;
  };
}
