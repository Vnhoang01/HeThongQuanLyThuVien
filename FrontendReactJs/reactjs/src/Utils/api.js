//Các hàm gọi API dùng chung, giúp xử lý lỗi thống nhất cho toàn hệ thống:
//- Server trả về { "message": "..." } khi có lỗi nghiệp vụ (VD: không xóa được admin còn phiếu mượn)
//- Frontend hiển thị đúng thông báo đó thay vì câu "Xóa thất bại" chung chung

import { authHeaders } from "./auth";

//Gọi API và tự động parse JSON, ném ra Error với message của server nếu có lỗi
export const apiFetch = async (url, options = {}) => {
  const response = await fetch(url, options);

  //Đọc nội dung trả về (có thể là JSON hoặc chuỗi)
  const raw = await response.text();
  let data = null;

  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch (error) {
      data = raw;
    }
  }

  if (!response.ok) {
    // Lấy thông báo lỗi từ Backend
    const message =
      data && typeof data === "object"
        ? data.message || data.detail || data.error || "Đã xảy ra lỗi"
        : typeof data === "string" && data.trim()
          ? data
          : "Đã xảy ra lỗi";

    const error = new Error(message);
    error.status = response.status;

    throw error;
  }

  return data;
};

//Header JSON + token đăng nhập
export const jsonHeaders = () => {
  return {
    "Content-type": "application/json",
    ...authHeaders(),
  };
};
