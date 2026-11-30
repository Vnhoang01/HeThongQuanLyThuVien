import React, { useState, useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { authHeaders } from "../Utils/auth";
import { apiFetch } from "../Utils/api";
import { toVietnamese } from "../Utils/format";

const API_BASE_URL = "http://localhost:8080";

const BookDetailList = () => {
  const navigate = useNavigate();

  // Thông tin cuốn sách đang xem
  const [book, setBook] = useState(null);

  // Lấy ID sách từ URL
  const { bookId } = useParams();

  // State lưu danh sách bản ghi sách
  const [bookDetails, setBookDetails] = useState([]);

  // State quản lý trạng thái tải dữ liệu
  const [loading, setLoading] = useState(true);

  // Gọi API lấy danh sách bản ghi thuộc sách được chọn
  useEffect(() => {
    apiFetch(`${API_BASE_URL}/book-details/book/${bookId}`, {
      headers: { ...authHeaders() },
    })
      .then((data) => {
        setBookDetails(data);
        setLoading(false);
      })
      .catch((error) => {
        console.error("Lỗi tải bản ghi sách", error);
        setLoading(false);
      });
  }, [bookId]);

  // Lấy thông tin cuốn sách theo ID
  useEffect(() => {
    apiFetch(`${API_BASE_URL}/books/${bookId}`, {
      headers: { ...authHeaders() },
    })
      .then((data) => {
        setBook(data);
      })
      .catch((error) => {
        console.error("Lỗi tải thông tin sách", error);
      });
  }, [bookId]);

  return (
    <div className="list-page">
      {/* Đầu trang */}
      <div className="page-header">
        <div>
          <h3 className="page-title">📚 Bản ghi sách</h3>
          <p className="page-subtitle">
            Danh sách các bản ghi thuộc cuốn sách ID: {bookId}
          </p>
        </div>

        <button
          className="btn btn-secondary"
          onClick={() => navigate("/books")}
        >
          ← Quay lại danh sách sách
        </button>
      </div>

            {/* Thông tin cuốn sách */}
      {book && (
        <div className="card mb-4 p-3">
          <div className="d-flex align-items-center gap-3">

            {/* Ảnh bìa */}
            {book.ImagePath ? (
              <img
                src={`${API_BASE_URL}${book.ImagePath}`}
                alt={`Ảnh bìa ${book.Name}`}
                style={{
                  width: "100px",
                  height: "140px",
                  objectFit: "cover",
                  borderRadius: "8px",
                }}
              />
            ) : (
              <div
                className="bg-light d-flex align-items-center justify-content-center"
                style={{
                  width: "100px",
                  height: "140px",
                  borderRadius: "8px",
                  flexShrink: 0,
                }}
              >
                📚
              </div>
            )}

            {/* Thông tin sách */}
            <div>
              <h5 className="mb-2">
                {toVietnamese(book.Name, true)}
              </h5>

              <p className="mb-1">
                Mã sách: {book.Id}
              </p>

              <p className="mb-1">
                Năm xuất bản: {book.YearOfPublication || "-"}
              </p>

              <p className="mb-1">
                Tổng số lượng: {book.TotalQuantity ?? 0}
              </p>

              <p className="mb-1">
                Số lượng còn lại: {book.AvailableQuantity ?? 0}
              </p>
            </div>

          </div>
        </div>
      )}

      {/* Bảng danh sách */}
      <div className="table-card">
        <div className="table-card-header">
          <span>Danh sách bản ghi sách</span>
          <span className="badge text-bg-primary">{bookDetails.length}</span>
        </div>

        {loading ? (
          <div className="loading-box">
            <div className="spinner-border text-primary" role="status"></div>
            <span>Đang tải dữ liệu...</span>
          </div>
        ) : bookDetails.length === 0 ? (
          <div className="table-empty">
            <div className="empty-icon">📚</div>
            <p>Cuốn sách này chưa có bản ghi nào.</p>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table list-table align-middle mb-0">
              <thead>
                <tr>
                  <th className="stt-cell">STT</th>
                  <th>Mã bản ghi</th>
                  <th>Tên bản ghi</th>
                  <th>Trạng thái</th>
                </tr>
              </thead>

              <tbody>
                {bookDetails.map((detail, index) => (
                  <tr key={detail.Id}>
                    <td className="stt-cell">{index + 1}</td>
                    <td>
                      <span className="id-badge">{detail.Barcode}</span>
                    </td>
                    <td className="cell-strong">
                      {toVietnamese(detail.Name, true)}
                    </td>
                    <td>{detail.Status}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default BookDetailList;
