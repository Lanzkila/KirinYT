'use strict';

const API = 'https://api.github.com/repos/Lanzkila/KirinYT';
const RELEASES_URL = 'https://github.com/Lanzkila/KirinYT/releases';
const $ = (id) => document.getElementById(id);

function formatDate(value) {
  if (!value) return 'Date unavailable';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Date unavailable';
  return 'Published ' + date.toLocaleDateString(undefined, {
    year: 'numeric', month: 'short', day: 'numeric'
  });
}

function formatCount(value) {
  const count = Number(value) || 0;
  if (count >= 1000000) return (count / 1000000).toFixed(1) + 'M';
  if (count >= 1000) return (count / 1000).toFixed(1) + 'K';
  return String(count);
}

async function fetchGitHub(path) {
  const controller = new AbortController();
  const timeout = window.setTimeout(() => controller.abort(), 10000);
  try {
    const response = await fetch(API + path, {
      headers: { Accept: 'application/vnd.github+json' },
      cache: 'no-store',
      signal: controller.signal
    });
    if (!response.ok) throw new Error('GitHub API returned HTTP ' + response.status);
    return await response.json();
  } finally {
    window.clearTimeout(timeout);
  }
}

function setReleaseCard(kind, release) {
  const isStable = kind === 'stable';
  const title = $(isStable ? 'stableVersion' : 'betaVersion');
  const date = $(isStable ? 'stableDate' : 'betaDate');
  const link = $(isStable ? 'stableLink' : 'betaLink');
  if (!title || !date || !link) return;

  if (!release) {
    title.textContent = isStable ? 'No stable release found' : 'No pre-release found';
    date.textContent = isStable
      ? 'Check the release archive for published versions.'
      : 'There is no published testing build at the moment.';
    link.href = RELEASES_URL;
    return;
  }

  title.textContent = release.name || release.tag_name || (isStable ? 'Latest stable' : 'Latest pre-release');
  date.textContent = formatDate(release.published_at);
  link.href = release.html_url || RELEASES_URL;
  if (isStable) {
    const heroDownload = $('heroDownload');
    const bottomDownload = $('bottomDownload');
    if (heroDownload) heroDownload.href = link.href;
    if (bottomDownload) bottomDownload.href = link.href;
  }
}

async function loadReleaseChannels() {
  try {
    const releases = await fetchGitHub('/releases?per_page=100');
    if (!Array.isArray(releases)) throw new Error('Unexpected releases response');

    const published = releases.filter((release) => !release.draft);
    const stable = published.find((release) => !release.prerelease) || null;
    const preRelease = published.find((release) => release.prerelease) || null;

    setReleaseCard('stable', stable);
    setReleaseCard('beta', preRelease);

    const totalDownloads = published.reduce((total, release) => {
      const assets = Array.isArray(release.assets) ? release.assets : [];
      return total + assets.reduce((sum, asset) => sum + (Number(asset.download_count) || 0), 0);
    }, 0);
    const stats = $('downloadCount');
    if (stats) stats.textContent = formatCount(totalDownloads);
  } catch (error) {
    console.warn('Could not load KirinYT release information:', error);
    const stableDate = $('stableDate');
    const betaDate = $('betaDate');
    if (stableDate) stableDate.textContent = 'Release information is temporarily unavailable.';
    if (betaDate) betaDate.textContent = 'Release information is temporarily unavailable.';
  }
}

async function loadRepositoryStats() {
  try {
    const repo = await fetchGitHub('');
    const stars = $('starCount');
    const forks = $('forkCount');
    if (stars) stars.textContent = formatCount(repo.stargazers_count);
    if (forks) forks.textContent = formatCount(repo.forks_count);
  } catch (error) {
    console.warn('Could not load KirinYT repository statistics:', error);
  }
}

function setupNavigation() {
  const toggle = $('menuToggle');
  const nav = $('siteNav');
  if (!toggle || !nav) return;

  toggle.addEventListener('click', () => {
    const expanded = toggle.getAttribute('aria-expanded') === 'true';
    toggle.setAttribute('aria-expanded', String(!expanded));
    toggle.setAttribute('aria-label', expanded ? 'Open navigation' : 'Close navigation');
    nav.classList.toggle('is-open', !expanded);
  });

  nav.querySelectorAll('a').forEach((link) => {
    link.addEventListener('click', () => {
      toggle.setAttribute('aria-expanded', 'false');
      toggle.setAttribute('aria-label', 'Open navigation');
      nav.classList.remove('is-open');
    });
  });
}

function setupFooter() {
  const year = $('copyrightYear');
  if (year) year.textContent = String(new Date().getFullYear());
}

setupNavigation();
setupFooter();
Promise.allSettled([loadReleaseChannels(), loadRepositoryStats()]);