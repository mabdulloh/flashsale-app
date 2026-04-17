package com.mabdulloh.flashsale.common.mapper;

import com.mabdulloh.flashsale.dto.response.Product;
import com.mabdulloh.flashsale.entity.ProductEntity;
import lombok.experimental.UtilityClass;

@UtilityClass
public class ProductMapper {

    public Product toProductDto(ProductEntity source) {
        return new Product(
                source.getId(),
                source.getName(),
                source.getStockQuantity(),
                source.getPrice()
        );
    }

    public ProductEntity toProductEntity(Product source) {
        return new ProductEntity(
                source.id(),
                source.name(),
                source.stockQuantity(),
                source.price()
        );
    }
}
