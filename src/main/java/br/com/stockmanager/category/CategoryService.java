package br.com.stockmanager.category;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.stockmanager.category.dto.CategoryRequest;
import br.com.stockmanager.category.dto.CategoryResponse;
import br.com.stockmanager.common.exception.ConflictException;
import br.com.stockmanager.common.exception.ResourceNotFoundException;
import br.com.stockmanager.common.text.PortugueseOrder;

@Service
public class CategoryService {

    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return findAllSorted().stream().map(CategoryResponse::from).toList();
    }

    /** Todas as categorias em ordem alfabética do português (acentos junto das letras sem acento). */
    @Transactional(readOnly = true)
    public List<Category> findAllSorted() {
        return repository.findAll().stream().sorted(PortugueseOrder.by(Category::getName)).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return CategoryResponse.from(getOrThrow(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw duplicateName(name);
        }
        return CategoryResponse.from(repository.save(new Category(name)));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getOrThrow(id);
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw duplicateName(name);
        }
        category.setName(name);
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(Long id) {
        Category category = getOrThrow(id);
        long products = repository.countProducts(id);
        if (products > 0) {
            throw new ConflictException("Não é possível excluir a categoria '" + category.getName()
                    + "': ela possui " + products + " produto(s) associado(s).");
        }
        repository.delete(category);
    }

    private Category getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada."));
    }

    private static ConflictException duplicateName(String name) {
        return new ConflictException("Já existe uma categoria com o nome '" + name + "'.");
    }
}
