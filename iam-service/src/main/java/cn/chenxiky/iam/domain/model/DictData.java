package cn.chenxiky.iam.domain.model;

/** 字典数据项：label/value + 排序 + 默认标记。 */
public class DictData {

    private final String dictCode;
    private final String dictType;
    private String dictLabel;
    private String dictValue;
    private int orderNum;
    private boolean isDefault;
    private DictStatus status;
    private String remark;

    public DictData(String dictCode, String dictType, String dictLabel, String dictValue,
                    int orderNum, boolean isDefault, DictStatus status, String remark) {
        if (dictLabel == null || dictLabel.isBlank()) throw new IllegalArgumentException("dictLabel 不能为空");
        if (dictValue == null || dictValue.isBlank()) throw new IllegalArgumentException("dictValue 不能为空");
        this.dictCode = dictCode;
        this.dictType = dictType;
        this.dictLabel = dictLabel;
        this.dictValue = dictValue;
        this.orderNum = orderNum;
        this.isDefault = isDefault;
        this.status = status == null ? DictStatus.ACTIVE : status;
        this.remark = remark;
    }

    public String getDictCode() { return dictCode; }
    public String getDictType() { return dictType; }
    public String getDictLabel() { return dictLabel; }
    public String getDictValue() { return dictValue; }
    public int getOrderNum() { return orderNum; }
    public boolean isDefault() { return isDefault; }
    public DictStatus getStatus() { return status; }
    public String getRemark() { return remark; }

    public void update(String dictLabel, Integer orderNum, Boolean isDefault, String remark) {
        if (dictLabel != null && !dictLabel.isBlank()) this.dictLabel = dictLabel;
        if (orderNum != null) this.orderNum = orderNum;
        if (isDefault != null) this.isDefault = isDefault;
        if (remark != null) this.remark = remark;
    }
}
