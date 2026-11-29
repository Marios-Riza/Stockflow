package com.stockflow.service;

import com.stockflow.dto.CategoryRequest;
import com.stockflow.exception.CategoryException;
import com.stockflow.model.Category;
import com.stockflow.repository.CategoryRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {
    private final CategoryRepository repository;
    public CategoryService(CategoryRepository repository) { this.repository = repository; }
    public List<Category> getCategories() { return repository.findAll(Sort.by("id")); }
    public Category getCategory(Long id) {
        return repository.findById(id).orElseThrow(() -> new CategoryException(404, "Category not found: " + id));
    }
    @Transactional
    public Category createCategory(CategoryRequest request) {
        return save(new Category(request.name().trim()));
    }
    @Transactional
    public Category updateCategory(Long id, CategoryRequest request) {
        Category category = getCategory(id);
        category.setName(request.name().trim());
        return save(category);
    }
    private Category save(Category category) {
        try {
            return repository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            if (hasConstraint(ex, "uk_categories_name_ci"))
                throw new CategoryException(409, "Category name already exists");
            throw ex;
        }
    }
    @Transactional
    public void deleteCategory(Long id) {
        try {
            repository.delete(getCategory(id));
            repository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (hasConstraint(ex, "fk_products_category"))
                throw new CategoryException(409, "Category is assigned to products");
            throw ex;
        }
    }
    private boolean hasConstraint(Throwable ex, String name) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                    && name.equalsIgnoreCase(violation.getConstraintName())) return true;
        }
        return false;
    }
}
