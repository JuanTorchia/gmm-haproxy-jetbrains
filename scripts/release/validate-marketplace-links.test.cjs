const assert = require('node:assert/strict');
const test = require('node:test');

const { validateMarketplaceLinks } = require('./validate-marketplace-links.cjs');

test('rejects a literal grave accent in a UTM value', () => {
  const xml = '<a href="https://example.test/guide?utm_content=haproxy-guide`">Guide</a>';

  assert.throws(
    () => validateMarketplaceLinks(xml),
    /utm_content.*grave accent/i,
  );
});

test('rejects an encoded %60 grave accent in a UTM value', () => {
  const xml = '<a href="https://example.test/guide?utm_content=haproxy-guide%60">Guide</a>';

  assert.throws(
    () => validateMarketplaceLinks(xml),
    /utm_content.*grave accent/i,
  );
});

test('rejects a still-encoded %60 sequence in a decoded UTM value', () => {
  const xml = '<a href="https://example.test/guide?utm_content=haproxy-guide%2560">Guide</a>';

  assert.throws(
    () => validateMarketplaceLinks(xml),
    /utm_content.*%60/i,
  );
});

test('accepts healthy UTM links after XML and URL decoding', () => {
  const xml = `
    <a href="https://example.test/guide?utm_source=jetbrains-marketplace&amp;utm_medium=listing&amp;utm_campaign=listing-links-202611&amp;utm_content=haproxy-jetbrains-guide">Guide</a>
    <a href="https://example.test/work?utm_content=haproxy%2Djetbrains%2Dwork">Work</a>
  `;

  assert.doesNotThrow(() => validateMarketplaceLinks(xml));
});

test('accepts ordinary links without UTM parameters', () => {
  const xml = `
    <a href="https://github.com/JuanTorchia/gmm-haproxy-jetbrains">Source</a>
    <a href="https://example.test/docs?section=code%60examples">Docs</a>
  `;

  assert.doesNotThrow(() => validateMarketplaceLinks(xml));
});
