/**
 * Response helpers for the media Worker.
 *
 * Every reply - success or failure - is JSON with `cache-control: no-store`. Nothing this Worker
 * returns may be stored by a shared cache, because the answer depends on who is asking.
 */

/**
 * A JSON response.
 *
 * @param {unknown} body
 * @param {number} [status]
 * @param {Record<string,string>} [headers]
 * @returns {Response}
 */
export function json(body, status = 200, headers = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
      ...headers,
    },
  });
}

/**
 * A refusal, shaped the same way everywhere so the Android app can branch on `error`.
 *
 * @param {string} code a stable machine-readable reason, never a stack trace
 * @param {number} status
 * @param {Record<string, unknown>} [extra]
 */
export function refuse(code, status, extra = {}) {
  return json({ error: code, ...extra }, status);
}

/**
 * Bytes as latin1-ish text, for reading a four character MP4 brand without a decoder.
 *
 * @param {Uint8Array} bytes
 * @param {number} offset
 * @param {number} length
 * @returns {string}
 */
export function ascii(bytes, offset, length) {
  let out = "";
  for (let i = 0; i < length; i += 1) {
    const index = offset + i;
    out += index < bytes.length ? String.fromCharCode(bytes[index]) : "\u0000";
  }
  return out;
}
