package cn.chenxiky.product.domain.repository;

import cn.chenxiky.product.domain.model.Product;
import cn.chenxiky.product.domain.model.ProductStatus;

import java.util.List;
import java.util.Optional;

/** 商品仓储。 */
public interface ProductRepository {

    Product save(Product product);

    Optional<Product> findById(String productId);

    Optional<Product> findByPdmGoodsCode(String pdmGoodsCode);

    List<Product> findPage(int offset, int limit, String status, String keyword);

    long count(String status, String keyword);
}
