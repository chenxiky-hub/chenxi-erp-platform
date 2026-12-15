package cn.chenxiky.product.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.product.application.ProductApplicationService;
import cn.chenxiky.product.domain.model.Product;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 商品接口：建品→立项→核验→可刊登。
 * 权限：product:goods:*。
 */
@RestController
@RequestMapping("/api/product")
public class ProductController {

    private final ProductApplicationService productApp;

    public ProductController(ProductApplicationService productApp) {
        this.productApp = productApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return R.ok(productApp.list(pageNum, pageSize, status, keyword));
    }

    @GetMapping("/{productId}")
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String productId) {
        return R.ok(productApp.toView(productApp.get(productId)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_product:goods:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, String> attributes = (Map<String, String>) body.get("attributes");
        Product p = productApp.create(
                (String) body.get("name"),
                (String) body.get("category"),
                (String) body.get("uom"),
                (String) body.get("remark"),
                attributes,
                (String) body.get("qcStandard"));
        return R.ok(productApp.toView(p));
    }

    @PostMapping("/{productId}/start-project")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> startProject(@PathVariable String productId) {
        return R.ok(productApp.toView(productApp.startProject(productId)));
    }

    @PostMapping("/{productId}/verify")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> verify(@PathVariable String productId,
                                         @RequestBody Map<String, Object> body) {
        boolean pass = Boolean.parseBoolean(String.valueOf(body.getOrDefault("pass", "true")));
        return R.ok(productApp.toView(productApp.verify(productId, pass)));
    }

    @PostMapping("/{productId}/mark-listable")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> markListable(@PathVariable String productId) {
        return R.ok(productApp.toView(productApp.markListable(productId)));
    }

    @PostMapping("/{productId}/reopen")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reopen(@PathVariable String productId) {
        return R.ok(productApp.toView(productApp.reopen(productId)));
    }

    @PostMapping("/{productId}/mark-listed")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> markListed(@PathVariable String productId) {
        return R.ok(productApp.toView(productApp.markListed(productId)));
    }
}
