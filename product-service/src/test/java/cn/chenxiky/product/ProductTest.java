package cn.chenxiky.product;

import cn.chenxiky.product.domain.model.Product;
import cn.chenxiky.product.domain.model.ProductStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 商品聚合状态机测试：建品→立项→核验→可刊登→上架。
 */
class ProductTest {

    private Product newProduct() {
        return new Product("prod-1", "PDM2612-00001", "蓝牙耳机 X1",
                "3C/音频", "PCS", "热销款");
    }

    @Test
    void create_withoutCode_isRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Product("p", "", "名", null, null, null));
    }

    @Test
    void fullLifecycle_createdToListed() {
        Product p = newProduct();
        assertEquals(ProductStatus.CREATED, p.getStatus());

        p.putAttribute("color", "黑色");
        p.setQcStandard("外观全检+功能抽检");
        p.startProject();
        assertEquals(ProductStatus.PROJECT, p.getStatus());

        p.verify(true);
        assertEquals(ProductStatus.VERIFIED, p.getStatus());

        p.markListable();
        assertEquals(ProductStatus.LISTABLE, p.getStatus());
        assertEquals(1, p.pullEvents().size(), "可刊登事件已发布");

        p.markListed();
        assertEquals(ProductStatus.LISTED, p.getStatus());
    }

    @Test
    void verifyReject_isTerminalAndReopenable() {
        Product p = newProduct();
        p.startProject();
        p.verify(false);
        assertEquals(ProductStatus.REJECTED, p.getStatus());
        assertTrue(p.getStatus().isTerminal());

        p.reopen();
        assertEquals(ProductStatus.CREATED, p.getStatus());
    }

    @Test
    void listable_requiresVerified() {
        Product p = newProduct();
        p.startProject();
        IllegalStateException ex = assertThrows(IllegalStateException.class, p::markListable);
        assertTrue(ex.getMessage().contains("可刊登"), ex.getMessage());
    }

    @Test
    void attributes_lockedAfterProject() {
        Product p = newProduct();
        p.startProject();
        p.putAttribute("color", "白");  // PROJECT 还能改
        p.verify(true);
        assertThrows(IllegalStateException.class, () -> p.putAttribute("color", "红"));
    }

    @Test
    void archive_fromAnyNonTerminal() {
        Product p = newProduct();
        p.archive();
        assertEquals(ProductStatus.ARCHIVED, p.getStatus());
        assertThrows(IllegalStateException.class, p::reopen);
    }
}
