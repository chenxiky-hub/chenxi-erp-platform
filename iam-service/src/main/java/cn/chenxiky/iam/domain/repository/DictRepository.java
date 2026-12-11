package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.DictType;

import java.util.List;
import java.util.Optional;

/** 字典仓储。 */
public interface DictRepository {

    DictType saveType(DictType type);

    Optional<DictType> findType(String dictType);

    List<DictType> findAllTypes();

    void deleteType(String dictType);

    void saveItem(String dictType, cn.chenxiky.iam.domain.model.DictData item);

    void deleteItem(String dictCode);

    Optional<cn.chenxiky.iam.domain.model.DictData> findItem(String dictCode);
}
