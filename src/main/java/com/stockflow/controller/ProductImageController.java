package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.service.ProductImageService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Product images", description = "Validated JPEG and PNG file uploads.")
@RestController
@RequestMapping("/api/products")
public class ProductImageController {
    private final ProductImageService service;
    public ProductImageController(ProductImageService service) { this.service = service; }

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload or replace image", description = "ADMIN or MANAGER; JPEG or PNG; max 2 MB input and 4 megapixels", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    @ApiResponse(responseCode = "400", description = "Invalid or unsupported image", content = @Content)
    @ApiResponse(responseCode = "413", description = "Upload too large", content = @Content)
    public ResponseEntity<Void> upload(@PathVariable("id") Long id, @RequestParam("file") MultipartFile file) {
        service.upload(id, file);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/image")
    @Operation(summary = "Remove product image", description = "ADMIN or MANAGER", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Void> remove(@PathVariable("id") Long id) {
        service.remove(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/{id}/image", produces = {"image/jpeg", "image/png"})
    @Operation(summary = "Retrieve product image", description = "Public; archived images are hidden")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public ResponseEntity<byte[]> image(@PathVariable("id") Long id) {
        return service.get(id, false).map(i -> ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(i.contentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(i.bytes())).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
