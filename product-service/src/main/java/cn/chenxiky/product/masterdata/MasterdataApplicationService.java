package cn.chenxiky.product.masterdata;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.product.infrastructure.persistence.CurrencyEntity;
import cn.chenxiky.product.infrastructure.persistence.CurrencyMapper;
import cn.chenxiky.product.infrastructure.persistence.PlatformMappingEntity;
import cn.chenxiky.product.infrastructure.persistence.PlatformMappingMapper;
import cn.chenxiky.product.infrastructure.persistence.ShopEntity;
import cn.chenxiky.product.infrastructure.persistence.ShopMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 主数据应用服务（masterdata BC）：店铺 / 平台映射 / 币种。
 * 跨域共享的「翻译字典」——平台对接时所有内外编码翻译的唯一口径。
 */
@Service
public class MasterdataApplicationService {

    private final ShopMapper shopMapper;
    private final PlatformMappingMapper mappingMapper;
    private final CurrencyMapper currencyMapper;

    public MasterdataApplicationService(ShopMapper shopMapper,
                                        PlatformMappingMapper mappingMapper,
                                        CurrencyMapper currencyMapper) {
        this.shopMapper = shopMapper;
        this.mappingMapper = mappingMapper;
        this.currencyMapper = currencyMapper;
    }

    // ===== 店铺 =====

    public Map<String, Object> listShops(int pageNum, int pageSize, String platform, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        List<ShopEntity> rows = shopMapper.selectList(Wrappers.<ShopEntity>lambdaQuery()
                .eq(platform != null && !platform.isBlank(), ShopEntity::getPlatform, platform)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ShopEntity::getShopCode, keyword)
                        .or().like(ShopEntity::getShopName, keyword))
                .orderByDesc(ShopEntity::getCreatedAt)
                .last("LIMIT " + size + " OFFSET " + (Math.max(1, pageNum) - 1) * size));
        long total = shopMapper.selectCount(Wrappers.<ShopEntity>lambdaQuery()
                .eq(platform != null && !platform.isBlank(), ShopEntity::getPlatform, platform)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ShopEntity::getShopCode, keyword)
                        .or().like(ShopEntity::getShopName, keyword)));
        return Map.of("rows", rows.stream().map(this::shopView).toList(),
                "total", total, "pageNum", Math.max(1, pageNum), "pageSize", size);
    }

    @Transactional
    public ShopEntity createShop(String shopCode, String shopName, String platform,
                                 String site, String currency, String remark) {
        if (shopCode == null || shopCode.isBlank()) throw new BizException(400, "店铺编码不能为空");
        if (shopName == null || shopName.isBlank()) throw new BizException(400, "店铺名不能为空");
        if (platform == null || platform.isBlank()) throw new BizException(400, "平台不能为空");
        if (shopMapper.selectCount(Wrappers.<ShopEntity>lambdaQuery()
                .eq(ShopEntity::getShopCode, shopCode)) > 0) {
            throw new BizException(409, "店铺编码已存在：" + shopCode);
        }
        ShopEntity e = new ShopEntity();
        e.setShopId("shop-" + UUID.randomUUID());
        e.setShopCode(shopCode);
        e.setShopName(shopName);
        e.setPlatform(platform.toUpperCase());
        e.setSite(site);
        e.setCurrency(currency == null || currency.isBlank() ? "USD" : currency.toUpperCase());
        e.setStatus("ACTIVE");
        e.setRemark(remark);
        e.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        shopMapper.insert(e);
        return e;
    }

    @Transactional
    public void updateShopStatus(String shopId, String status) {
        ShopEntity e = shopMapper.selectById(shopId);
        if (e == null) throw new BizException(404, "店铺不存在：" + shopId);
        e.setStatus(status);
        shopMapper.updateById(e);
    }

    // ===== 平台映射 =====

    public Map<String, Object> listMappings(String mapType, String platform, String keyword) {
        List<PlatformMappingEntity> rows = mappingMapper.selectList(Wrappers.<PlatformMappingEntity>lambdaQuery()
                .eq(mapType != null && !mapType.isBlank(), PlatformMappingEntity::getMapType, mapType)
                .eq(platform != null && !platform.isBlank(), PlatformMappingEntity::getPlatform, platform)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(PlatformMappingEntity::getInternalKey, keyword)
                        .or().like(PlatformMappingEntity::getExternalKey, keyword))
                .orderByDesc(PlatformMappingEntity::getUpdatedAt)
                .last("LIMIT 200"));
        return Map.of("rows", rows.stream().map(this::mappingView).toList(), "total", rows.size());
    }

    /** 翻译查询：内部码 → 外部码（平台对接高频调用）。 */
    public String toExternal(String mapType, String platform, String internalKey) {
        PlatformMappingEntity e = mappingMapper.selectOne(Wrappers.<PlatformMappingEntity>lambdaQuery()
                .eq(PlatformMappingEntity::getMapType, mapType)
                .eq(PlatformMappingEntity::getPlatform, platform)
                .eq(PlatformMappingEntity::getInternalKey, internalKey)
                .eq(PlatformMappingEntity::getStatus, "ACTIVE"));
        return e == null ? null : e.getExternalKey();
    }

    /** 反查：外部码 → 内部码。 */
    public String toInternal(String mapType, String platform, String externalKey) {
        PlatformMappingEntity e = mappingMapper.selectOne(Wrappers.<PlatformMappingEntity>lambdaQuery()
                .eq(PlatformMappingEntity::getMapType, mapType)
                .eq(PlatformMappingEntity::getPlatform, platform)
                .eq(PlatformMappingEntity::getExternalKey, externalKey)
                .eq(PlatformMappingEntity::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        return e == null ? null : e.getInternalKey();
    }

    @Transactional
    public PlatformMappingEntity upsertMapping(String mapType, String platform,
                                               String internalKey, String externalKey, String extJson) {
        if (mapType == null || platform == null || internalKey == null || externalKey == null) {
            throw new BizException(400, "映射类型/平台/内外编码都不能为空");
        }
        PlatformMappingEntity e = mappingMapper.selectOne(Wrappers.<PlatformMappingEntity>lambdaQuery()
                .eq(PlatformMappingEntity::getMapType, mapType)
                .eq(PlatformMappingEntity::getPlatform, platform)
                .eq(PlatformMappingEntity::getInternalKey, internalKey));
        if (e == null) {
            e = new PlatformMappingEntity();
            e.setMappingId("map-" + UUID.randomUUID());
            e.setMapType(mapType.toUpperCase());
            e.setPlatform(platform.toUpperCase());
            e.setInternalKey(internalKey);
            e.setExternalKey(externalKey);
            e.setExtJson(extJson);
            e.setStatus("ACTIVE");
            e.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            mappingMapper.insert(e);
        } else {
            e.setExternalKey(externalKey);
            e.setExtJson(extJson);
            e.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            mappingMapper.updateById(e);
        }
        return e;
    }

    // ===== 币种 =====

    public List<Map<String, Object>> listCurrencies() {
        return currencyMapper.selectList(Wrappers.<CurrencyEntity>lambdaQuery()
                        .orderByAsc(CurrencyEntity::getCurrencyCode))
                .stream().map(c -> {
                    Map<String, Object> v = new LinkedHashMap<String, Object>();
                    v.put("currencyCode", c.getCurrencyCode());
                    v.put("currencyName", c.getCurrencyName());
                    v.put("symbol", c.getSymbol());
                    v.put("precision", c.getPrecision());
                    v.put("status", c.getStatus());
                    v.put("remark", c.getRemark() == null ? "" : c.getRemark());
                    return v;
                }).toList();
    }

    // ===== 视图 =====

    private Map<String, Object> shopView(ShopEntity e) {
        Map<String, Object> v = new LinkedHashMap<String, Object>();
        v.put("shopId", e.getShopId());
        v.put("shopCode", e.getShopCode());
        v.put("shopName", e.getShopName());
        v.put("platform", e.getPlatform());
        v.put("site", e.getSite() == null ? "" : e.getSite());
        v.put("currency", e.getCurrency());
        v.put("status", e.getStatus());
        v.put("authExpires", e.getAuthExpires() == null ? "" : e.getAuthExpires().toString());
        v.put("remark", e.getRemark() == null ? "" : e.getRemark());
        return v;
    }

    private Map<String, Object> mappingView(PlatformMappingEntity e) {
        Map<String, Object> v = new LinkedHashMap<String, Object>();
        v.put("mappingId", e.getMappingId());
        v.put("mapType", e.getMapType());
        v.put("platform", e.getPlatform());
        v.put("internalKey", e.getInternalKey());
        v.put("externalKey", e.getExternalKey());
        v.put("extJson", e.getExtJson() == null ? "" : e.getExtJson());
        v.put("status", e.getStatus());
        return v;
    }
}
