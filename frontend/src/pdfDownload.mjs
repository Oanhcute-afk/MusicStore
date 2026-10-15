// Pure conversion, also used by regression tests. No token or URL is embedded in the file.
export function decodePdf(payload) {
  if (!payload || typeof payload.base64 !== 'string' || !Number.isSafeInteger(payload.size) || payload.size < 12) {
    throw new Error('Máy chủ không trả về dữ liệu PDF hợp lệ.');
  }
  const raw = atob(payload.base64);
  if (raw.length !== payload.size || !raw.startsWith('%PDF-') || !raw.slice(-1024).trimEnd().endsWith('%%EOF')) {
    throw new Error('Dữ liệu PDF bị thiếu hoặc không đúng định dạng.');
  }
  return Uint8Array.from(raw, c => c.charCodeAt(0));
}
export async function downloadPdf(api, endpoint, filename) {
  // JSON endpoint deliberately has no .pdf suffix or attachment header. IDM should not take over the HTTP response.
  const response = await api.get(endpoint, {
    responseType: 'json',
    timeout: 60000,
    headers: {
      Accept: 'application/json'
    }
  });
  const bytes = decodePdf(response.data);
  const blob = new Blob([bytes], {
    type: 'application/pdf'
  });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  anchor.style.display = 'none';
  document.body.appendChild(anchor);
  try {
    anchor.click();
  } finally {
    anchor.remove();
    // Allow the browser to consume the Blob before revoking its local URL.
    setTimeout(() => URL.revokeObjectURL(url), 60000);
  }
}
