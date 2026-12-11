const assert = require('node:assert/strict');
const { describe, it } = require('node:test');
const { fetchWithRetry, githubHeaders, retryDelay } = require('./fetch-haproxy-corpus.cjs');

const response = (status, headers = {}) => new Response('body', { status, headers });
const noSleep = () => Promise.resolve();

describe('fetch-haproxy-corpus', () => {
  it('sends the GitHub token only when GITHUB_TOKEN is set', () => {
    assert.deepEqual(githubHeaders({ GITHUB_TOKEN: 'abc' }, { Accept: 'x' }), { Accept: 'x', Authorization: 'Bearer abc' });
    assert.deepEqual(githubHeaders({}, { Accept: 'x' }), { Accept: 'x' });
  });

  it('retries a 403 rate limit and returns the later success', async () => {
    const replies = [response(403, { 'x-ratelimit-remaining': '0' }), response(200)];
    const result = await fetchWithRetry('https://api.github.com/x', {}, {
      fetchImpl: () => Promise.resolve(replies.shift()), sleep: noSleep,
    });
    assert.equal(result.status, 200);
  });

  it('retries a 429 and gives up with the status after the last attempt', async () => {
    await assert.rejects(
      fetchWithRetry('https://api.github.com/x', {}, { fetchImpl: () => Promise.resolve(response(429)), sleep: noSleep }),
      /429/,
    );
  });

  it('does not retry a plain 403 or a 404', async () => {
    for (const status of [403, 404]) {
      let calls = 0;
      const result = await fetchWithRetry('https://api.github.com/x', {}, {
        fetchImpl: () => { calls++; return Promise.resolve(response(status)); }, sleep: noSleep,
      });
      assert.equal(result.status, status);
      assert.equal(calls, 1);
    }
  });

  it('waits for Retry-After, then the rate-limit reset, then backs off exponentially', () => {
    const now = 1_000_000;
    assert.equal(retryDelay(response(429, { 'retry-after': '7' }), 0, now), 7000);
    assert.equal(retryDelay(response(403, { 'x-ratelimit-remaining': '0', 'x-ratelimit-reset': '1010' }), 0, now), 10_000);
    assert.ok(retryDelay(response(500), 0, now) < retryDelay(response(500), 2, now));
    assert.equal(retryDelay(response(429, { 'retry-after': '99999' }), 0, now), 60_000);
  });
});
