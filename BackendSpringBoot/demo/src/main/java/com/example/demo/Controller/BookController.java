package com.example.demo.Controller;

import com.example.demo.entities.Book;
import com.example.demo.Services.BookService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
// Định nghĩa API
@RequestMapping("/books")
@CrossOrigin(origins = "*")
public class BookController {

    @Autowired
    public BookService bookService;

    // Phương thức lấy toàn bộ dữ liệu
    @GetMapping
    public List<Book> getAllBook() {
        return bookService.getAllBook();
    }

    // Phương thức lấy 1 bản ghi
    @GetMapping("/{Id}")
    public Book getBookById(@PathVariable Long Id) {
        return bookService.getBookById(Id);
    }

    // Thêm sách và ảnh
    @PostMapping(value = "/create", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String createBook(
            @RequestPart("book") Book book,
            @RequestPart(value = "image", required = false) MultipartFile image) {

        bookService.createBook(book, image);

        return "Thêm thành công";
    }

    // Sửa sách và ảnh
    @PutMapping(value = "/{Id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String updateBook(
            @PathVariable Long Id,

            @RequestPart("book") Book book,

            @RequestPart(value = "image", required = false) MultipartFile image,

            @RequestParam(value = "removeImage", defaultValue = "false") boolean removeImage) {

        bookService.updateBook(
                Id,
                book,
                image,
                removeImage);

        return "Sửa thành công";
    }

    // Phương thức để xóa dữ liệu
    @DeleteMapping("/{Id}")
    public String deleteBook(@PathVariable Long Id) {

        bookService.deleteBook(Id);

        return "Xóa thành công";
    }
}