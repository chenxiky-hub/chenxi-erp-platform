package cn.chenxiky.iam.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DictType 聚合根：一个字典类型 + 其下字典数据项。
 * 前端下拉/单选的统一口径来源（如 order_status、currency、platform）。
 *
 * <p>不变量：同一类型下 dictValue 唯一；默认项可有 0 或 1 个。
 */
public class DictType {

    private final String dictType;
    private String dictName;
    private DictStatus status;
    private String remark;
    private final Map<String, DictData> items = new LinkedHashMap<>();

    public DictType(String dictType, String dictName, DictStatus status, String remark) {
        if (dictType == null || dictType.isBlank()) throw new IllegalArgumentException("dictType 不能为空");
        if (dictName == null || dictName.isBlank()) throw new IllegalArgumentException("dictName 不能为空");
        this.dictType = dictType;
        this.dictName = dictName;
        this.status = status == null ? DictStatus.ACTIVE : status;
        this.remark = remark;
    }

    public String getDictType() { return dictType; }
    public String getDictName() { return dictName; }
    public DictStatus getStatus() { return status; }
    public String getRemark() { return remark; }
    public List<DictData> getItems() { return List.copyOf(items.values()); }

    public void update(String dictName, String remark) {
        if (dictName != null && !dictName.isBlank()) this.dictName = dictName;
        if (remark != null) this.remark = remark;
    }

    public void disable() { this.status = DictStatus.DISABLED; }
    public void enable() { this.status = DictStatus.ACTIVE; }

    /** 新增数据项（同 value 幂等覆盖）。 */
    public void putItem(DictData data) {
        items.put(data.getDictValue(), data);
    }

    public void removeItem(String dictValue) {
        items.remove(dictValue);
    }

    /** 仓储重建聚合用。 */
    public void loadItems(List<DictData> loaded) {
        items.clear();
        if (loaded != null) loaded.forEach(i -> items.put(i.getDictValue(), i));
    }
}
