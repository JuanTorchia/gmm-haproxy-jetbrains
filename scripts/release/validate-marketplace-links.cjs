const fs = require('node:fs');

function decodeXmlAttribute(value) {
  return value
    .replace(/&#(\d+);/g, (_, decimal) => String.fromCodePoint(Number(decimal)))
    .replace(/&#x([0-9a-f]+);/gi, (_, hex) => String.fromCodePoint(Number.parseInt(hex, 16)))
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>');
}

function validateMarketplaceLinks(xml) {
  const hrefs = [...xml.matchAll(/<a\b[^>]*\bhref\s*=\s*(["'])(.*?)\1/gis)]
    .map((match) => decodeXmlAttribute(match[2]));

  for (const href of hrefs) {
    const url = new URL(href);
    for (const [name, value] of url.searchParams) {
      if (/^utm_/i.test(name) && value.includes('`')) {
        throw new Error(`${name} contains a grave accent in ${href}`);
      }
      if (/^utm_/i.test(name) && /%60/i.test(value)) {
        throw new Error(`${name} contains an encoded %60 grave accent in ${href}`);
      }
    }
  }
}

if (require.main === module) {
  const [pluginXml, extra] = process.argv.slice(2);
  if (!pluginXml || extra) {
    console.error('Usage: node scripts/release/validate-marketplace-links.cjs <plugin.xml>');
    process.exitCode = 2;
  } else {
    try {
      validateMarketplaceLinks(fs.readFileSync(pluginXml, 'utf8'));
      console.log(`Marketplace links are valid: ${pluginXml}`);
    } catch (error) {
      console.error(`Marketplace link validation failed: ${error.message}`);
      process.exitCode = 1;
    }
  }
}

module.exports = { validateMarketplaceLinks };
