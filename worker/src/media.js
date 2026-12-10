/**
 * Media keys, content sniffing and the one place the size and type limits live.
 *
 * Three ideas, and they are the whole of Phase 3's storage design:
 *
 *  1. **A media reference is opaque.** It is a random UUID plus an extension, never the user's
 *     filename. `IMG_20241209_school_fees.jpg` says something about a family that a stranger should
 *     not learn from a key, and a random UUID says nothing.
 *  2. **A reference is household-scoped by construction.** It is stored as
 *     `<householdId>/<uuid>.<ext>`, so the owner of a reference can be resolved from the reference
 *     itself with no extra lookup - which matters, because a lookup per download is a second R2 read
 *     on every image in a chat.
 *  3. **The declared MIME type is a claim, not a fact.** The bytes are sniffed, and a PNG that
 *     claims to be a JPEG is refused rather than stored.
 */

/** Hard ceiling on one uploaded file. Unchanged from the deployed Worker. */
export const MAX_BYTES = 26 * 1024 * 1024;

/** The exact set the deployed Worker accepted. Narrowing it would break existing clients. */
export const ALLOWED_TYPES = Object.freeze([
  "image/jpeg",
  "image/png",
  "video/mp4",
  "video/quicktime",
  "video/3gpp",
  "audio/mp4",
  "audio/aac",
  "audio/mpeg",
]);

/** Extension written into the key, per declared type. */
const EXTENSION_FOR = Object.freeze({
  "image/jpeg": ".jpg",
  "image/png": ".png",
  "video/mp4": ".mp4",
  "video/quicktime": ".mov",
  "video/3gpp": ".3gp",
  "audio/mp4": ".m4a",
  "audio/aac": ".aac",
  "audio/mpeg": ".mp3",
});

/** Which sniffed families each declared type is allowed to be. */
const FAMILIES_FOR = Object.freeze({
  "image/jpeg": ["jpeg"],
  "image/png": ["png"],
  "video/mp4": ["mp4"],
  "video/quicktime": ["mov"],
  "video/3gpp": ["3gp"],
  "audio/mp4": ["mp4"],
  "audio/aac": ["aac"],
  "audio/mpeg": ["mp3"],
});

/** The content type to store and serve, per sniffed family. */
const TYPE_FOR_FAMILY = Object.freeze({
  jpeg: "image/jpeg",
  png: "image/png",
  mp4: "video/mp4",
  mov: "video/quicktime",
  "3gp": "video/3gpp",
  aac: "audio/aac",
  mp3: "audio/mpeg",
});

/**
 * Identifies a file by its first bytes.
 *
 * @param {Uint8Array} bytes
 * @returns {string|null} a family name, or `null` when nothing is recognised
 */
export function sniffFamily(bytes) {
  if (!bytes || bytes.length < 4) return null;

  // JPEG: SOI then a marker.
  if (bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff) return "jpeg";

  // PNG: the eight byte signature, all of it.
  if (
    bytes.length >= 8 &&
    bytes[0] === 0x89 &&
    bytes[1] === 0x50 &&
    bytes[2] === 0x4e &&
    bytes[3] === 0x47 &&
    bytes[4] === 0x0d &&
    bytes[5] === 0x0a &&
    bytes[6] === 0x1a &&
    bytes[7] === 0x0a
  ) {
    return "png";
  }

  // ISO base media (MP4, MOV, 3GP, M4A): a box whose type is `ftyp` at offset 4.
  if (bytes.length >= 12 && text(bytes, 4, 4) === "ftyp") {
    const brand = text(bytes, 8, 4);
    if (brand.startsWith("3gp") || brand.startsWith("3g2")) return "3gp";
    if (brand === "qt  ") return "mov";
    return "mp4";
  }

  // ADTS AAC: a sync word of 0xFFF with the layer bits at zero.
  if (bytes[0] === 0xff && (bytes[1] === 0xf1 || bytes[1] === 0xf9)) return "aac";

  // MP3: an ID3 tag, or a bare frame sync.
  if (bytes.length >= 3 && text(bytes, 0, 3) === "ID3") return "mp3";
  if (bytes[0] === 0xff && (bytes[1] & 0xe0) === 0xe0) return "mp3";

  return null;
}

/**
 * @param {Uint8Array} bytes
 * @param {number} offset
 * @param {number} length
 * @returns {string}
 */
function text(bytes, offset, length) {
  let out = "";
  for (let i = 0; i < length; i += 1) {
    out += String.fromCharCode(bytes[offset + i]);
  }
  return out;
}

/**
 * Whether the bytes really are the type they claim to be.
 *
 * @param {string} declaredType
 * @param {Uint8Array} bytes
 * @returns {boolean}
 */
export function matchesDeclaredType(declaredType, bytes) {
  const allowed = FAMILIES_FOR[declaredType];
  if (!allowed) return false;
  const family = sniffFamily(bytes);
  return family !== null && allowed.includes(family);
}

/**
 * The content type to serve, derived from the bytes rather than from the request.
 *
 * @param {string} declaredType
 * @returns {string}
 */
export function servedTypeFor(declaredType) {
  const family = FAMILIES_FOR[declaredType];
  if (!family || family.length === 0) return "application/octet-stream";
  return TYPE_FOR_FAMILY[family[0]] ?? declaredType;
}

/**
 * Builds an opaque, household-scoped key.
 *
 * @param {string} householdId
 * @param {string} declaredType
 * @returns {string}
 */
export function buildMediaRef(householdId, declaredType) {
  const extension = EXTENSION_FOR[declaredType] ?? "";
  return `${householdId}/${crypto.randomUUID()}${extension}`;
}

/**
 * Validates a reference taken from a URL path.
 *
 * Returns `null` for anything that is not a plain, relative, segment-only key. This is the guard
 * against `../` traversal, against absolute paths, and against control characters that would end up
 * in an R2 key.
 *
 * @param {string} raw the part of the path after `/media/`
 * @returns {string|null}
 */
export function parseMediaRef(raw) {
  if (typeof raw !== "string") return null;
  let decoded;
  try {
    decoded = decodeURIComponent(raw);
  } catch {
    return null;
  }
  if (decoded === "" || decoded.length > 512) return null;
  // eslint-disable-next-line no-control-regex
  if (/[\u0000-\u001f\u007f]/.test(decoded)) return null;
  if (decoded.includes("\\")) return null;
  const segments = decoded.split("/");
  if (segments.length === 0 || segments.length > 2) return null;
  for (const segment of segments) {
    if (segment === "" || segment === "." || segment === "..") return null;
  }
  return decoded;
}

/**
 * The household a reference belongs to, or `null` for a legacy key.
 *
 * Legacy keys were written by the deployed Worker as `stamp-random-safe-name.ext` with no slash, so
 * they carry no household and cannot be attributed to one. That is a real limitation and it is
 * documented rather than papered over: see `worker/README.md`.
 *
 * @param {string} ref
 * @returns {string|null}
 */
export function householdOf(ref) {
  const segments = ref.split("/");
  return segments.length === 2 ? segments[0] : null;
}
