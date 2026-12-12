package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.DictData;
import cn.chenxiky.iam.domain.model.DictType;
import cn.chenxiky.iam.domain.repository.DictRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 字典应用服务：字典类型/数据 CRUD + 前端选项查询（value/label 形式，带缓存友好结构）。
 */
@Service
public class DictApplicationService {

    private final DictRepository dictRepository;

    public DictApplicationService(DictRepository dictRepository) {
        this.dictRepository = dictRepository;
    }

    /** 类型列表（keyword 模糊匹配类型编码/名称）。 */
    public List<DictType> listTypes(String keyword) {
        return dictRepository.findAllTypes().stream()
                .filter(t -> keyword == null || keyword.isBlank()
                        || t.getDictType().contains(keyword.trim())
                        || t.getDictName().contains(keyword.trim()))
                .toList();
    }

    /** 全量类型（兼容旧调用）。 */
    public List<DictType> listTypes() {
        return listTypes(null);
    }

    public DictType getType(String dictType) {
        return dictRepository.findType(dictType)
                .orElseThrow(() -> new BizException(404, "字典类型不存在：" + dictType));
    }

    /** 数据项列表（keyword 模糊匹配 label/value，供管理端检索）。 */
    public List<DictData> listItems(String dictType, String keyword) {
        DictType type = getType(dictType);
        return type.getItems().stream()
                .filter(i -> keyword == null || keyword.isBlank()
                        || i.getDictLabel().contains(keyword.trim())
                        || i.getDictValue().contains(keyword.trim()))
                .sorted(java.util.Comparator.comparingInt(DictData::getOrderNum))
                .toList();
    }

    /** 前端下拉选项：[{label, value, isDefault}]，只返回启用项。 */
    public List<Map<String, Object>> optionsOf(String dictType) {
        DictType type = getType(dictType);
        if (type.getStatus() != cn.chenxiky.iam.domain.model.DictStatus.ACTIVE) {
            throw new BizException(409, "字典类型已停用：" + dictType);
        }
        return type.getItems().stream()
                .filter(i -> i.getStatus() == cn.chenxiky.iam.domain.model.DictStatus.ACTIVE)
                .sorted(java.util.Comparator.comparingInt(DictData::getOrderNum))
                .map(i -> Map.<String, Object>of(
                        "label", i.getDictLabel(),
                        "value", i.getDictValue(),
                        "isDefault", i.isDefault()))
                .toList();
    }

    @Transactional
    public DictType createType(String dictType, String dictName, String remark) {
        if (dictRepository.findType(dictType).isPresent()) {
            throw new BizException(409, "字典类型已存在：" + dictType);
        }
        return dictRepository.saveType(new DictType(dictType, dictName, null, remark));
    }

    @Transactional
    public DictType updateType(String dictType, String dictName, String remark) {
        DictType type = getType(dictType);
        type.update(dictName, remark);
        return dictRepository.saveType(type);
    }

    @Transactional
    public void deleteType(String dictType) {
        getType(dictType);
        dictRepository.deleteType(dictType);
    }

    @Transactional
    public DictData addItem(String dictType, String dictLabel, String dictValue,
                            Integer orderNum, Boolean isDefault, String remark) {
        DictType type = getType(dictType);
        Optional<DictData> dup = type.getItems().stream()
                .filter(i -> i.getDictValue().equals(dictValue)).findFirst();
        if (dup.isPresent()) {
            throw new BizException(409, "同类型下 value 已存在：" + dictType + "/" + dictValue);
        }
        DictData item = new DictData("dict-" + UUID.randomUUID(), dictType, dictLabel, dictValue,
                orderNum == null ? 0 : orderNum, Boolean.TRUE.equals(isDefault), null, remark);
        dictRepository.saveItem(dictType, item);
        return item;
    }

    @Transactional
    public DictData updateItem(String dictCode, String dictLabel, Integer orderNum,
                               Boolean isDefault, String remark) {
        DictData item = dictRepository.findItem(dictCode)
                .orElseThrow(() -> new BizException(404, "字典数据不存在"));
        item.update(dictLabel, orderNum, isDefault, remark);
        dictRepository.saveItem(item.getDictType(), item);
        return item;
    }

    @Transactional
    public void deleteItem(String dictCode) {
        dictRepository.findItem(dictCode)
                .orElseThrow(() -> new BizException(404, "字典数据不存在"));
        dictRepository.deleteItem(dictCode);
    }
}
