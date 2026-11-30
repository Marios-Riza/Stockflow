package com.stockflow.exception;

import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleUploadTooLarge(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(413).body(new ApiError(413, "Image upload must be at most 2 MB", Map.of()));
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ApiError> handleAuth(AuthException ex) {
        var response = ResponseEntity.status(ex.getStatus());
        if (ex.getStatus() == 429) response.header("Retry-After", "60");
        return response.body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(PurchaseOrderException.class)
    public ResponseEntity<ApiError> handlePurchaseOrder(PurchaseOrderException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(SalesOrderException.class)
    public ResponseEntity<ApiError> handleSalesOrder(SalesOrderException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(CustomerException.class)
    public ResponseEntity<ApiError> handleCustomer(CustomerException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(SupplierException.class)
    public ResponseEntity<ApiError> handleSupplier(SupplierException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(InvalidSearchException.class)
    public ResponseEntity<ApiError> handleInvalidSearch(InvalidSearchException ex) {
        return ResponseEntity.badRequest().body(new ApiError(400, ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(CategoryException.class)
    public ResponseEntity<ApiError> handleCategory(CategoryException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(new ApiError(ex.getStatus(), ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiError> handleProductNotFound(ProductNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(404, ex.getMessage(), Map.of()));
    }

    @ExceptionHandler(DuplicateSkuException.class)
    public ResponseEntity<ApiError> handleDuplicateSku(DuplicateSkuException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(409, ex.getMessage(), Map.of("sku", "SKU already exists")));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.merge(error.getField(),
                        error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage(),
                        (first, second) -> first.equals(second) ? first : first + "; " + second));
        return ResponseEntity.badRequest()
                .body(new ApiError(400, "Validation failed", errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiError(400, "Invalid or missing JSON request body", Map.of()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiError(400, "Invalid request parameter",
                        Map.of(ex.getName(), "Invalid value")));
    }
}
