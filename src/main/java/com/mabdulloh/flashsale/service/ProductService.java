package com.mabdulloh.flashsale.service;

import com.mabdulloh.flashsale.common.exception.ProductNotFoundException;
import com.mabdulloh.flashsale.common.mapper.ProductMapper;
import com.mabdulloh.flashsale.entity.ProductEntity;
import com.mabdulloh.flashsale.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    public void updateProductStockQuantity(Long productId, Integer amount) {
        var productEntity = findById(productId);
        var updatedEntity = productEntity.setStockQuantity(productEntity.getStockQuantity() + amount);
        ProductMapper.toProductDto(updateProductEntity(updatedEntity));
    }

    private ProductEntity updateProductEntity(ProductEntity updatedEntity) {
        return productRepository.save(updatedEntity);
    }

    private ProductEntity findById(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + productId));
    }
}
