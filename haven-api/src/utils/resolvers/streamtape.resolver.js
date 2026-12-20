const { axiosGet, UA_FIREFOX, cheerio } = require('../resolver-helpers');

async function checkSTLink(url, { signal } = {}) {
  try {
    const res = await axiosGet(url, {
      method: 'HEAD',
      signal,
      headers: {
        'User-Agent': UA_FIREFOX,
        'Referer': 'https://streamtape.com/'
      },
      timeout: 5500,
      maxRedirects: 0,
      validateStatus: () => true
    });

    const contentType = res.headers['content-type'] || '';
    if (contentType.includes('application/json')) {
      return null;
    }

    if ([301, 302, 303, 307, 308].includes(res.status)) {
      const location = res.headers['location'];
      if (location) {
        return location.startsWith('//') ? 'https:' + location : location;
      }
    }
  } catch (e) {
    console.error('[ST RESOLVER] Error en HEAD validation:', e.message);
    return null;
  }
  return null;
}

/**
 * Evaluador seguro y sin `eval()` para expresiones de enlace de Streamtape:
 * admite únicamente literales entre comillas simples/dobles, concatenación con `+`,
 * paréntesis y llamadas `.substring(start[, end])` / `.slice(start[, end])`.
 */
function evaluateStreamtapeExpression(expr) {
  if (typeof expr !== 'string' || !expr.trim() || expr.length > 4096) {
    return null;
  }

  let pos = 0;
  const len = expr.length;

  function skipWs() {
    while (pos < len && /\s/.test(expr[pos])) pos++;
  }

  function parseStringLiteral() {
    const quote = expr[pos];
    if (quote !== "'" && quote !== '"') return null;
    pos++;
    let out = '';
    while (pos < len) {
      const ch = expr[pos++];
      if (ch === quote) return out;
      if (ch === '\\') {
        if (pos >= len) return null;
        const esc = expr[pos++];
        if (esc === 'n') out += '\n';
        else if (esc === 'r') out += '\r';
        else if (esc === 't') out += '\t';
        else if (esc === 'x' && /^[0-9a-fA-F]{2}/.test(expr.slice(pos, pos + 2))) {
          out += String.fromCharCode(parseInt(expr.slice(pos, pos + 2), 16));
          pos += 2;
        } else if (esc === 'u' && /^[0-9a-fA-F]{4}/.test(expr.slice(pos, pos + 4))) {
          out += String.fromCharCode(parseInt(expr.slice(pos, pos + 4), 16));
          pos += 4;
        } else {
          out += esc;
        }
      } else {
        out += ch;
      }
    }
    return null;
  }

  function parseIntArg() {
    skipWs();
    const start = pos;
    if (expr[pos] === '-') pos++;
    while (pos < len && /[0-9]/.test(expr[pos])) pos++;
    if (pos === start || (pos === start + 1 && expr[start] === '-')) return null;
    return Number.parseInt(expr.slice(start, pos), 10);
  }

  function parseAtom() {
    skipWs();
    if (pos >= len) return null;
    if (expr[pos] === "'" || expr[pos] === '"') {
      return parseStringLiteral();
    }
    if (expr[pos] === '(') {
      pos++;
      const inner = parseExpr();
      if (inner === null) return null;
      skipWs();
      if (expr[pos] !== ')') return null;
      pos++;
      return inner;
    }
    return null;
  }

  function parseTerm() {
    let value = parseAtom();
    if (value === null) return null;
    while (true) {
      skipWs();
      if (expr[pos] !== '.') break;
      pos++;
      const methodMatch = /^(substring|slice)\b/.exec(expr.slice(pos));
      if (!methodMatch) return null;
      const method = methodMatch[1];
      pos += method.length;
      skipWs();
      if (expr[pos] !== '(') return null;
      pos++;
      const arg1 = parseIntArg();
      if (arg1 === null) return null;
      skipWs();
      let arg2;
      if (expr[pos] === ',') {
        pos++;
        arg2 = parseIntArg();
        if (arg2 === null) return null;
        skipWs();
      }
      if (expr[pos] !== ')') return null;
      pos++;
      value = arg2 === undefined ? value[method](arg1) : value[method](arg1, arg2);
    }
    return value;
  }

  function parseExpr() {
    let acc = parseTerm();
    if (acc === null) return null;
    while (true) {
      skipWs();
      if (expr[pos] !== '+') break;
      pos++;
      const rhs = parseTerm();
      if (rhs === null) return null;
      acc += rhs;
    }
    return acc;
  }

  const parsed = parseExpr();
  skipWs();
  if (parsed === null || pos !== len) return null;
  return parsed;
}

async function extractStreamtape(pageUrl, { signal } = {}) {
  console.log(`[ST RESOLVER] Resolviendo: ${pageUrl}`);
  try {
    let html;
    try {
      const res = await axiosGet(pageUrl, {
        signal,
        headers: { 'User-Agent': UA_FIREFOX },
        timeout: 5500
      });
      html = res.data;
    } catch (e) {
      if (signal?.aborted) throw e;
      console.error('[ST RESOLVER] Error descargando página:', e.message);
      return null;
    }

    const $ = cheerio.load(html);
    const scriptElems = $('script').toArray();

    for (const el of scriptElems) {
      const scriptContent = $(el).html();
      if (!scriptContent) continue;

      const regex = /document\.getElementById\(['"]([^'"]+)['"]\)\.innerHTML\s*=\s*(.+?);/g;
      let match;

      while ((match = regex.exec(scriptContent)) !== null) {
        const link = evaluateStreamtapeExpression(match[2]);

        if (!link) continue;

        let fullLink = link;
        if (fullLink.startsWith('//')) {
          fullLink = 'https:' + fullLink;
        } else if (fullLink.startsWith('/')) {
          fullLink = 'https://streamtape.com' + fullLink;
        }

        // Validar y obtener la redirección real
        const validUrl = await checkSTLink(fullLink, { signal });
        if (validUrl) {
          console.log('[ST RESOLVER] URL directa resuelta exitosamente:', validUrl);
          return validUrl;
        }
      }
    }

    console.log('[ST RESOLVER] No se encontró ningún enlace válido');
    return null;
  } catch (e) {
    console.error('[ST RESOLVER] Error general:', e.message);
    return null;
  }
}

module.exports = { extractStreamtape, evaluateStreamtapeExpression };
