let accessToken = null;
let refreshPromise = null;
let onAuthCleared = null;

export function setAccessToken(token) {
  accessToken = token;
}

export function getAccessToken() {
  return accessToken;
}

export function registerAuthClearListener(fn) {
  onAuthCleared = fn;
}

export async function silentRefresh() {
  if (refreshPromise) return refreshPromise;
  refreshPromise = fetch('/api/auth/refresh', {
    method: 'POST',
    credentials: 'include',
    headers: { 'X-Requested-With': 'XMLHttpRequest' },
  })
    .then(async (res) => {
      if (!res.ok) {
        accessToken = null;
        return null;
      }
      const data = await res.json();
      accessToken = data.accessToken;
      return data;
    })
    .catch(() => {
      accessToken = null;
      return null;
    })
    .finally(() => {
      refreshPromise = null;
    });
  return refreshPromise;
}

export async function api(path, { method = 'GET', body, headers = {}, retry = true } = {}) {
  const opts = {
    method,
    credentials: 'include',
    headers: { ...headers },
  };
  if (accessToken) {
    opts.headers.Authorization = `Bearer ${accessToken}`;
  }
  if (body instanceof FormData) {
    opts.body = body;
  } else if (body !== undefined) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }

  let res;
  try {
    res = await fetch(path, opts);
  } catch {
    const err = new Error('Cannot reach the server. Check your internet connection and try again.');
    err.code = 'NETWORK_ERROR';
    throw err;
  }
  if (res.status === 401 && retry && !path.startsWith('/api/auth/')) {
    const refreshed = await silentRefresh();
    if (refreshed) {
      return api(path, { method, body, headers, retry: false });
    }
    if (onAuthCleared) onAuthCleared();
  }

  if (res.status === 204) return null;
  const text = await res.text();
  const data = text ? safeJson(text) : null;
  if (!res.ok) {
    // A 5xx with no JSON body comes from the dev proxy / gateway, i.e. the API server itself is down.
    const serverDown = res.status >= 500 && !data;
    const fieldMsg =
      data?.fields && Object.keys(data.fields).length > 0
        ? Object.entries(data.fields)
            .map(([k, v]) => `${k}: ${v}`)
            .join(', ')
        : null;
    const err = new Error(
      serverDown
        ? 'The server is not running or is still starting. Please start the backend (port 8080) and retry.'
        : fieldMsg || data?.message || `Request failed (${res.status})`
    );
    if (serverDown) err.code = 'SERVER_UNAVAILABLE';
    else err.code = data?.error;
    err.status = res.status;
    err.fields = data?.fields;
    throw err;
  }
  return data;
}

function safeJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

export function toQuery(params) {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') sp.set(k, String(v));
  });
  const q = sp.toString();
  return q ? `?${q}` : '';
}

/** Compresses large phone photos client-side before upload (helps rural low-bandwidth networks). */
export async function compressImage(file, maxSide = 1280, quality = 0.82) {
  if (!file || !file.type.startsWith('image/')) return file;
  return new Promise((resolve) => {
    const img = new Image();
    const url = URL.createObjectURL(file);
    img.onload = () => {
      URL.revokeObjectURL(url);
      const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
      const canvas = document.createElement('canvas');
      canvas.width = Math.max(1, Math.round(img.width * scale));
      canvas.height = Math.max(1, Math.round(img.height * scale));
      const ctx = canvas.getContext('2d');
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
      canvas.toBlob(
        (blob) => {
          if (!blob) return resolve(file);
          resolve(new File([blob], 'harvest.jpg', { type: 'image/jpeg' }));
        },
        'image/jpeg',
        quality
      );
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      resolve(file);
    };
    img.src = url;
  });
}
