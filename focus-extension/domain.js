/* Plain ASCII hostnames only: no URLs, paths, ports or wildcard patterns. */
function parseDomains(raw) {
  if (typeof raw !== 'string' || raw.length > 4000) throw new Error('도메인 입력은 4,000자 이하로 작성해 주세요.');
  const domains = raw.split(/[\n,]/).map(value => value.trim().toLowerCase()).filter(Boolean);
  const unique = [...new Set(domains)];
  if (unique.length > 20) throw new Error('차단 사이트는 최대 20개까지 설정할 수 있습니다.');
  for (const name of unique) {
    const labels = name.split('.');
    const valid = name.length <= 253 && labels.length >= 2 && labels.every(label =>
      label.length <= 63 && /^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$/.test(label));
    const tld = labels.at(-1);
    const validTld = /^[a-z]{2,63}$/.test(tld) || /^xn--[a-z0-9-]{2,59}$/.test(tld);
    if (!valid || !validTld || /\.(localhost|local|internal|test|invalid|example)$/.test(name)) {
      throw new Error(`올바른 일반 도메인만 입력하세요: ${name}`);
    }
  }
  return unique;
}
if (typeof module !== 'undefined') module.exports = {parseDomains};
