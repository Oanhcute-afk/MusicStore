export function requestMessage(error, online = true) {
  if (!online) return 'Bạn đang mất kết nối Internet. Hãy kiểm tra mạng rồi thử lại.';
  const status = error?.response?.status;
  if (status === 401) return 'Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại.';
  if (status === 403) return 'Bạn không có quyền truy cập nội dung này.';
  if (status === 404) return 'Không tìm thấy nội dung hoặc nội dung không còn hiển thị.';
  if (status === 429) return 'Máy chủ đang giới hạn yêu cầu. Vui lòng thử lại sau.';
  if (status >= 500 || ['ECONNABORTED', 'ETIMEDOUT', 'ERR_NETWORK'].includes(error?.code)) {
    return 'Chưa thể kết nối hoặc máy chủ đang bận/khởi động. Vui lòng thử lại.';
  }
  const message = error?.response?.data?.error || error?.response?.data?.message;
  return typeof message === 'string' && message.trim() ? message : 'Không tải được dữ liệu. Vui lòng thử lại.';
}
