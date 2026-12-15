package cn.chenxiky.product.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.product.domain.event.ProductListableEvent;
import cn.chenxiky.product.domain.model.Product;
import cn.chenxiky.product.domain.model.ProductStatus;
import cn.chenxiky.product.domain.repository.ProductRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 商品仓储实现：attributes JSON 序列化 + outbox 同事务。 */
@Repository
public class ProductRepositoryImpl implements ProductRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ProductMapper productMapper;
    private final ProductOutboxMapper outboxMapper;

    public ProductRepositoryImpl(ProductMapper productMapper, ProductOutboxMapper outboxMapper) {
        this.productMapper = productMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public Product save(Product product) {
        ProductEntity row = toEntity(product);
        if (productMapper.selectById(product.id()) == null) {
            row.setCreatedAt(now());
            productMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            productMapper.updateById(row);
        }
        for (DomainEvent event : product.pullEvents()) {
            ProductOutboxEntity e = new ProductOutboxEntity();
            e.setEventId(UUID.randomUUID().toString());
            e.setAggregateId(product.id());
            if (event instanceof ProductListableEvent ev) {
                e.setPayload(String.format(
                        "{\"topic\":\"product.listable\",\"pdmGoodsCode\":\"%s\",\"name\":\"%s\"}",
                        ev.pdmGoodsCode(), ev.name()));
            }
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return product;
    }

    @Override
    public Optional<Product> findById(String productId) {
        return Optional.ofNullable(productMapper.selectById(productId)).map(this::toAggregate);
    }

    @Override
    public Optional<Product> findByPdmGoodsCode(String pdmGoodsCode) {
        return Optional.ofNullable(productMapper.selectOne(Wrappers.<ProductEntity>lambdaQuery()
                        .eq(ProductEntity::getPdmGoodsCode, pdmGoodsCode)))
                .map(this::toAggregate);
    }

    @Override
    public List<Product> findPage(int offset, int limit, String status, String keyword) {
        return productMapper.selectList(Wrappers.<ProductEntity>lambdaQuery()
                        .eq(status != null && !status.isBlank(), ProductEntity::getStatus, status)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(ProductEntity::getPdmGoodsCode, keyword)
                                .or().like(ProductEntity::getName, keyword)
                                .or().like(ProductEntity::getCategory, keyword))
                        .orderByDesc(ProductEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String status, String keyword) {
        return productMapper.selectCount(Wrappers.<ProductEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), ProductEntity::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ProductEntity::getPdmGoodsCode, keyword)
                        .or().like(ProductEntity::getName, keyword)
                        .or().like(ProductEntity::getCategory, keyword)));
    }

    private ProductEntity toEntity(Product p) {
        ProductEntity e = new ProductEntity();
        e.setProductId(p.getProductId());
        e.setPdmGoodsCode(p.getPdmGoodsCode());
        e.setName(p.getName());
        e.setCategory(p.getCategory());
        try {
            e.setAttributes(JSON.writeValueAsString(p.getAttributes()));
        } catch (Exception ex) {
            e.setAttributes("{}");
        }
        e.setQcStandard(p.getQcStandard());
        e.setUom(p.getUom());
        e.setStatus(p.getStatus().name());
        e.setRemark(p.getRemark());
        return e;
    }

    private Product toAggregate(ProductEntity e) {
        Product p = new Product(e.getProductId(), e.getPdmGoodsCode(), e.getName(),
                e.getCategory(), e.getUom(), e.getRemark());
        p.loadStatus(ProductStatus.of(e.getStatus()));
        p.loadQcStandard(e.getQcStandard());
        Map<String, String> attrs = new LinkedHashMap<>();
        try {
            attrs = JSON.readValue(e.getAttributes() == null ? "{}" : e.getAttributes(), Map.class);
        } catch (Exception ignored) { }
        p.loadAttributes(attrs);
        return p;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
