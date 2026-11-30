package com.example.demo.Services;

import com.example.demo.entities.Book;
import com.example.demo.Exceptions.DeleteRestrictedException;
import com.example.demo.Repositories.BookDetailRepository;
import com.example.demo.Repositories.BookRepository;
import com.example.demo.Repositories.CategoryRepository;
import com.example.demo.Repositories.AuthorRepository;
import com.example.demo.Repositories.PublisherRepository;
import com.example.demo.entities.Author;
import com.example.demo.entities.Category;
import com.example.demo.entities.Publisher;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.List;

@Service
public class BookService {

    @Autowired
    public BookRepository bookRepository;

    // Dùng để kiểm tra sách còn bản ghi (bản sách) nào tham chiếu không
    @Autowired
    public BookDetailRepository bookDetailRepository;

    // Các kho thể loại / tác giả / nhà xuất bản, dùng để tìm bản ghi theo Id khi
    // thêm / sửa sách
    @Autowired
    public CategoryRepository categoryRepository;

    @Autowired
    public AuthorRepository authorRepository;

    @Autowired
    public PublisherRepository publisherRepository;

    // Logger ghi nhận lỗi khi xử lý file ảnh
    private static final Logger logger = LoggerFactory.getLogger(BookService.class);

    // Dung lượng tối đa: 5 MB
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;

    // Giới hạn số pixel để tránh ảnh có kích thước giải nén quá lớn
    private static final long MAX_IMAGE_PIXELS = 20_000_000L;

    // Giới hạn chiều rộng và chiều cao
    private static final int MAX_IMAGE_DIMENSION = 10000;

    // Đường dẫn URL ảnh
    private static final String IMAGE_URL_PREFIX = "/uploads/books/";

    // Thư mục lưu ảnh lấy từ application.properties
    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    // Phương thức lấy tất cả bản ghi
    public List<Book> getAllBook() {
        return bookRepository.findAll();
    }

    // Phương thức lấy 1 bản ghi theo id
    public Book getBookById(Long Id) {
        return bookRepository.findById(Id)
                .orElseThrow(() -> new RuntimeException("Không có book phù hợp"));
    }

    // Kiểm tra định dạng, dung lượng và kích thước ảnh
    private String validateImage(MultipartFile image) {

        if (image.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File ảnh không được để trống");
        }

        if (image.getSize() > MAX_IMAGE_SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dung lượng ảnh không được vượt quá 5 MB");
        }

        try (
                InputStream inputStream = image.getInputStream();

                ImageInputStream imageStream = ImageIO.createImageInputStream(inputStream)) {

            if (imageStream == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "File ảnh không hợp lệ");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);

            if (!readers.hasNext()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Định dạng ảnh không được hỗ trợ");
            }

            ImageReader reader = readers.next();

            try {

                reader.setInput(imageStream, true, true);

                String format = reader.getFormatName()
                        .toLowerCase(Locale.ROOT);

                if (!format.equals("jpeg")
                        && !format.equals("jpg")
                        && !format.equals("png")) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Chỉ chấp nhận ảnh JPEG hoặc PNG");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0
                        || height <= 0
                        || width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Kích thước ảnh không hợp lệ hoặc quá lớn");
                }

                // Thử giải mã ảnh để phát hiện file ảnh lỗi
                BufferedImage decodedImage = reader.read(0);

                if (decodedImage == null) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "File ảnh bị lỗi hoặc không hợp lệ");
                }

                decodedImage.flush();

                return format.equals("png") ? "png" : "jpg";

            } finally {

                reader.dispose();
            }

        } catch (IOException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Không thể đọc file ảnh",
                    e);
        }
    }

    // Lưu ảnh vào thư mục trên máy chủ
    private String saveBookImage(MultipartFile image) {

        // Kiểm tra ảnh trước khi lưu
        String extension = validateImage(image);

        Path booksDirectory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize()
                .resolve("books")
                .normalize();

        Path destination = null;

        try {

            // Tạo thư mục nếu chưa tồn tại
            Files.createDirectories(booksDirectory);

            // Tạo tên file duy nhất
            String fileName = UUID.randomUUID()
                    + "." + extension;

            destination = booksDirectory.resolve(fileName)
                    .normalize();

            // Ngăn đường dẫn vượt khỏi thư mục lưu ảnh
            if (!destination.startsWith(booksDirectory)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Đường dẫn ảnh không hợp lệ");
            }

            // Lưu file ảnh
            try (InputStream inputStream = image.getInputStream()) {

                Files.copy(inputStream, destination);
            }

            // Trả về đường dẫn để lưu vào Database
            return IMAGE_URL_PREFIX + fileName;

        } catch (IOException e) {

            // Dọn file nếu quá trình ghi bị lỗi giữa chừng
            if (destination != null) {

                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupError) {
                    logger.warn("Không thể dọn file ảnh lỗi", cleanupError);
                }
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không thể lưu ảnh sách",
                    e);
        }
    }

    // Phương thức lưu dữ liệu
    // Thêm sách và lưu ảnh nếu người dùng chọn
    public Book createBook(Book book, MultipartFile image) {

        // Tìm lại thể loại, tác giả, nhà xuất bản theo Id
        applyRelations(book);

        // Không cho phép Frontend tự chỉ định đường dẫn ảnh
        book.setImagePath(null);

        String savedImagePath = null;

        // Nếu có ảnh được gửi lên
        if (image != null && !image.isEmpty()) {

            savedImagePath = saveBookImage(image);

            book.setImagePath(savedImagePath);
        }

        try {

            return bookRepository.save(book);

        } catch (RuntimeException e) {

            // Nếu lưu Database thất bại thì dọn ảnh mới
            deleteBookImageQuietly(savedImagePath);

            throw e;
        }
    }

    // Phương thức sửa dữ liệu
    // Sửa thông tin sách và cập nhật ảnh
    public Book updateBook(
            Long Id,
            Book book,
            MultipartFile image,
            boolean removeImage) {

        Book existingBook = this.getBookById(Id);

        // Cập nhật thông tin sách
        existingBook.setName(book.getName());
        existingBook.setYearOfPublication(book.getYearOfPublication());
        existingBook.setTotalQuantity(book.getTotalQuantity());
        existingBook.setAvailableQuantity(book.getAvailableQuantity());
        existingBook.setStatus(book.getStatus());
        existingBook.setDescription(book.getDescription());

        // Cập nhật quan hệ nếu Frontend gửi Id
        if (book.getCategory() != null) {
            existingBook.setCategory(resolveCategory(book.getCategory()));
        }

        if (book.getAuthor() != null) {
            existingBook.setAuthor(resolveAuthor(book.getAuthor()));
        }

        if (book.getPublisher() != null) {
            existingBook.setPublisher(resolvePublisher(book.getPublisher()));
        }

        // Lưu đường dẫn ảnh hiện tại
        String oldImagePath = existingBook.getImagePath();

        String newImagePath = null;

        boolean hasNewImage = image != null && !image.isEmpty();

        // Ưu tiên ảnh mới nếu người dùng tải lên
        if (hasNewImage) {

            newImagePath = saveBookImage(image);

            existingBook.setImagePath(newImagePath);

        } else if (removeImage) {

            // Xóa ảnh nếu người dùng yêu cầu
            existingBook.setImagePath(null);
        }

        try {

            Book updatedBook = bookRepository.save(existingBook);

            // Chỉ xóa ảnh cũ sau khi Database lưu thành công
            if ((hasNewImage || removeImage)
                    && oldImagePath != null
                    && !oldImagePath.equals(existingBook.getImagePath())) {

                deleteBookImageQuietly(oldImagePath);
            }

            return updatedBook;

        } catch (RuntimeException e) {

            // Database thất bại: giữ ảnh cũ, dọn ảnh mới
            deleteBookImageQuietly(newImagePath);

            throw e;
        }
    }

    // Tìm bản ghi thể loại / tác giả / nhà xuất bản theo Id mà frontend gửi lên
    private void applyRelations(Book book) {

        if (book.getCategory() != null) {
            book.setCategory(resolveCategory(book.getCategory()));
        }

        if (book.getAuthor() != null) {
            book.setAuthor(resolveAuthor(book.getAuthor()));
        }

        if (book.getPublisher() != null) {
            book.setPublisher(resolvePublisher(book.getPublisher()));
        }
    }

    // Thể loại: lấy đúng bản ghi trong DB theo Id (nếu không có thì báo lỗi)
    private Category resolveCategory(Category category) {

        if (category.getId() == null) {
            throw new RuntimeException("Thể loại không hợp lệ");
        }

        return categoryRepository.findById(category.getId())
                .orElseThrow(() -> new RuntimeException("Không có thể loại phù hợp"));
    }

    // Tác giả: lấy đúng bản ghi trong DB theo Id
    private Author resolveAuthor(Author author) {

        if (author.getId() == null) {
            throw new RuntimeException("Tác giả không hợp lệ");
        }

        return authorRepository.findById(author.getId())
                .orElseThrow(() -> new RuntimeException("Không có tác giả phù hợp"));
    }

    // Nhà xuất bản: lấy đúng bản ghi trong DB theo Id
    private Publisher resolvePublisher(Publisher publisher) {

        if (publisher.getId() == null) {
            throw new RuntimeException("Nhà xuất bản không hợp lệ");
        }

        return publisherRepository.findById(publisher.getId())
                .orElseThrow(() -> new RuntimeException("Không có nhà xuất bản phù hợp"));
    }

    // Xóa ảnh an toàn, không làm gián đoạn nghiệp vụ chính
    private void deleteBookImageQuietly(String imagePath) {

        if (imagePath == null || imagePath.isBlank()) {
            return;
        }

        // Chỉ xử lý ảnh nằm trong thư mục ảnh sách
        if (!imagePath.startsWith(IMAGE_URL_PREFIX)) {
            return;
        }

        String fileName = imagePath.substring(IMAGE_URL_PREFIX.length());

        // Chỉ chấp nhận tên file UUID.jpg hoặc UUID.png
        if (!fileName.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(jpg|png)")) {
            return;
        }

        Path booksDirectory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize()
                .resolve("books")
                .normalize();

        Path imageFile = booksDirectory.resolve(fileName)
                .normalize();

        if (!imageFile.startsWith(booksDirectory)) {
            return;
        }

        try {

            Files.deleteIfExists(imageFile);

        } catch (IOException | SecurityException e) {

            // Ghi log nhưng không làm hỏng thao tác Database
            logger.warn(
                    "Không thể xóa file ảnh: {}",
                    imagePath,
                    e);
        }
    }

    // Phương thức xóa dữ liệu
    // Sách còn bản ghi sách (book_details) thì không được xóa
    public Book deleteBook(Long Id) {

        Book existingBook = this.getBookById(Id);

        long soBanSach = bookDetailRepository.countByBookId(Id);

        if (soBanSach > 0) {
            throw new DeleteRestrictedException("Không thể xóa sách \"" + existingBook.getName()
                    + "\" vì còn " + soBanSach + " bản ghi sách thuộc cuốn sách này. "
                    + "Vui lòng xóa các bản ghi sách đó trước.");
        }

        // Xóa sách khỏi Database trước
        bookRepository.deleteById(Id);

        // Chỉ xóa ảnh sau khi xóa sách thành công
        deleteBookImageQuietly(existingBook.getImagePath());

        return existingBook;
    }
}