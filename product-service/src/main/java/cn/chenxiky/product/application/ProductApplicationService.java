package cn.chenxiky.product.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.product.domain.model.Product;
import cn.chenxiky.product.domain.model.ProductStatus;
import cn.chenxiky.product.domain.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 商品应用服务：建品→立项→核验→可刊登链路。
 * pdmGoodsCode 自动生成：PDM + 年月 + 序号。
 */
@Service
public class ProductApplicationService {

    private final ProductRepository repository;

    public ProductApplicationService(ProductRepository repository) {
        this.repository = repository;
    }

    public Map<String, Object> list(int pageNum, int pageSize, String status, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<Product> rows = repository.findPage((num - 1) * size, size, status, keyword);
        long total = repository.count(status, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public Product get(String productId) {
        return repository.findById(productId)
                .orElseThrow(() -> new BizException(404, "商品不存在：" + productId));
    }

    /** 建品。 */
    @Transactional
    public Product create(String name, String category, String uom, String remark,
                          Map<String, String> attributes, String qcStandard) {
        String productId = "prod-" + UUID.randomUUID();
        Product product = new Product(productId, nextPdmCode(), name, category, uom, remark);
        if (attributes != null) attributes.forEach(product::putAttribute);
        if (qcStandard != null && !qcStandard.isBlank()) product.setQcStandard(qcStandard);
        return repository.save(product);
    }

    @Transactional
    public Product startProject(String productId) {
        Product p = get(productId);
        try {
            p.startProject();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(p);
    }

    @Transactional
    public Product verify(String productId, boolean pass) {
        Product p = get(productId);
        try {
            p.verify(pass);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(p);
    }

    @Transactional
    public Product markListable(String productId) {
        Product p = get(productId);
        try {
            p.markListable();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(p);
    }

    @Transactional
    public Product reopen(String productId) {
        Product p = get(productId);
        try {
            p.reopen();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(p);
    }

    @Transactional
    public Product markListed(String productId) {
        Product p = get(productId);
        try {
            p.markListed();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(p);
    }

    public Map<String, Object> toView(Product p) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("productId", p.getProductId());
        v.put("pdmGoodsCode", p.getPdmGoodsCode());
        v.put("name", p.getName());
        v.put("category", p.getCategory() == null ? "" : p.getCategory());
        v.put("attributes", p.getAttributes());
        v.put("qcStandard", p.getQcStandard() == null ? "" : p.getQcStandard());
        v.put("uom", p.getUom());
        v.put("status", p.getStatus().name());
        v.put("remark", p.getRemark() == null ? "" : p.getRemark());
        return v;
    }

    private String nextPdmCode() {
        String ym = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMM"));
        return "PDM" + ym + String.format("%05d",
                (int) (System.currentTimeMillis() % 100000));
    }
}
