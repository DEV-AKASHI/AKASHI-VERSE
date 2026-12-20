/** Recover a year only from release metadata or an explicit parenthesized title year. */
function releaseYear(info = {}) {
  for (const value of [info.year, info.startDate, info.releaseDate, info.release_date,
    info.first_air_date, info.infoValues?.emitido]) {
    const match = String(value || '').match(/\b(18[789]\d|19\d{2}|20\d{2}|2100)\b/);
    if (match) return Number(match[1]);
  }
  const titleYear = String(info.title || '').match(/\((18[789]\d|19\d{2}|20\d{2}|2100)\)\s*$/);
  return titleYear ? Number(titleYear[1]) : null;
}
module.exports = { releaseYear };
