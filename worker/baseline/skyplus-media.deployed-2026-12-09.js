/**
 * The Worker that was deployed to Cloudflare on 2026-12-09, kept verbatim as the baseline.
 *
 * This file is **not** the Worker entry point - `worker/wrangler.toml` points at
 * `src/worker.js`. It is here so the security diff is reviewable without a Cloudflare login:
 * read this next to `src/worker.js` and the five findings of A-01 are visible in the source.
 *
 * Retrieved read-only from the deployed script on 2026-12-10. It was never in this repository
 * before. Nothing here has been edited.
 *
 * ## What is wrong with it
 *
 * 1. `acceptUpload` only refuses when `REQUIRE_AUTH === "true"`. The deployed binding is
 *    `REQUIRE_AUTH = "false"`, so **anyone can upload**.
 * 2. When it does check, it checks only that *some* `Authorization` header exists. It never
 *    verifies a signature, an issuer, an audience or an expiry.
 * 3. `serveMedia` has no authentication at all, and answers with
 *    `cache-control: public, max-age=31536000, immutable` - one year, publicly cacheable.
 * 4. Keys are `stamp-random-original-filename.ext`, so the household is unknowable and the
 *    user's own filename (which can contain a person's name) is published.
 * 5. The declared MIME type is trusted, so a renamed file of any kind is stored and served back
 *    with that type.
 */

const MAX_BYTES = 26 * 1024 * 1024;

const ALLOWED_TYPES = new Set([
  "image/jpeg",
  "image/png",
  "video/mp4",
  "video/quicktime",
  "video/3gpp",
  "audio/mp4",
  "audio/aac",
  "audio/mpeg",
]);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname.startsWith("/media/")) {
      return serveMedia(url, env);
    }
    if (request.method === "POST" && (url.pathname === "/" || url.pathname === "")) {
      return acceptUpload(request, url, env);
    }
    return json({ error: "not found" }, 404);
  },
};

async function serveMedia(url, env) {
  const key = decodeURIComponent(url.pathname.slice("/media/".length));
  if (!key || key.includes("..")) return json({ error: "bad key" }, 400);
  const object = await env.MEDIA_BUCKET.get(key);
  if (!object) return json({ error: "not found" }, 404);
  const headers = new Headers();
  object.writeHttpMetadata(headers);
  headers.set("etag", object.httpEtag);
  headers.set("cache-control", "public, max-age=31536000, immutable");
  return new Response(object.body, { headers });
}

async function acceptUpload(request, url, env) {
  const auth = request.headers.get("authorization") ?? "";
  if (!auth && env.REQUIRE_AUTH === "true") {
    return json({ error: "unauthorized" }, 401);
  }
  const contentType = request.headers.get("content-type") ?? "";
  if (!contentType.includes("multipart/form-data")) {
    return json({ error: "expected multipart/form-data" }, 415);
  }
  const declared = Number(request.headers.get("content-length") ?? "0");
  if (declared > MAX_BYTES) {
    return json({ error: "file too large", limit: MAX_BYTES }, 413);
  }
  let form;
  try {
    form = await request.formData();
  } catch {
    return json({ error: "could not read the form" }, 400);
  }
  const file = form.get("file");
  if (!file || typeof file === "string") {
    return json({ error: 'expected a file in the field named "file"' }, 400);
  }
  const type = file.type || "application/octet-stream";
  if (!ALLOWED_TYPES.has(type)) {
    return json({ error: "unsupported type", type }, 415);
  }
  const bytes = await file.arrayBuffer();
  if (bytes.byteLength > MAX_BYTES) {
    return json({ error: "file too large", limit: MAX_BYTES }, 413);
  }
  const key = buildKey(file.name, type);
  await env.MEDIA_BUCKET.put(key, bytes, {
    httpMetadata: {
      contentType: type,
      cacheControl: "public, max-age=31536000, immutable",
    },
  });
  return json({ url: url.origin + "/media/" + key }, 200);
}

function buildKey(name, type) {
  const safe = String(name || "file").replace(/[^a-zA-Z0-9._-]/g, "_").slice(-80);
  const stamp = Date.now();
  const random = crypto.randomUUID().slice(0, 8);
  const hasExtension = /\.[a-zA-Z0-9]{2,5}$/.test(safe);
  const extension = hasExtension ? "" : extensionFor(type);
  return stamp + "-" + random + "-" + safe + extension;
}

function extensionFor(type) {
  switch (type) {
    case "image/jpeg": return ".jpg";
    case "image/png": return ".png";
    case "video/mp4": return ".mp4";
    case "video/quicktime": return ".mov";
    case "video/3gpp": return ".3gp";
    case "audio/mp4": return ".m4a";
    case "audio/aac": return ".aac";
    case "audio/mpeg": return ".mp3";
    default: return "";
  }
}

function json(body, status) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}
