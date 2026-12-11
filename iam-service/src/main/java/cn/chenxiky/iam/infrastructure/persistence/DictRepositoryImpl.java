package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.DictData;
import cn.chenxiky.iam.domain.model.DictStatus;
import cn.chenxiky.iam.domain.model.DictType;
import cn.chenxiky.iam.domain.repository.DictRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 字典仓储实现。 */
@Repository
public class DictRepositoryImpl implements DictRepository {

    private final DictTypeMapper typeMapper;
    private final DictDataMapper dataMapper;

    public DictRepositoryImpl(DictTypeMapper typeMapper, DictDataMapper dataMapper) {
        this.typeMapper = typeMapper;
        this.dataMapper = dataMapper;
    }

    @Override
    public DictType saveType(DictType type) {
        DictTypeEntity e = toEntity(type);
        if (typeMapper.selectById(type.getDictType()) == null) {
            e.setUpdatedAt(LocalDateTime.now());
            typeMapper.insert(e);
        } else {
            e.setUpdatedAt(LocalDateTime.now());
            typeMapper.updateById(e);
        }
        return type;
    }

    @Override
    public Optional<DictType> findType(String dictType) {
        return Optional.ofNullable(typeMapper.selectById(dictType)).map(t -> {
            DictType domain = toDomain(t);
            domain.loadItems(findItemsByType(dictType));
            return domain;
        });
    }

    @Override
    public List<DictType> findAllTypes() {
        return typeMapper.selectList(Wrappers.<DictTypeEntity>lambdaQuery()
                        .orderByAsc(DictTypeEntity::getDictType))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteType(String dictType) {
        dataMapper.delete(Wrappers.<DictDataEntity>lambdaQuery()
                .eq(DictDataEntity::getDictType, dictType));
        typeMapper.deleteById(dictType);
    }

    @Override
    public void saveItem(String dictType, DictData item) {
        DictDataEntity e = toEntity(item);
        if (dataMapper.selectById(e.getDictCode()) == null) {
            dataMapper.insert(e);
        } else {
            dataMapper.updateById(e);
        }
    }

    @Override
    public void deleteItem(String dictCode) {
        dataMapper.deleteById(dictCode);
    }

    @Override
    public Optional<DictData> findItem(String dictCode) {
        return Optional.ofNullable(dataMapper.selectById(dictCode)).map(this::toDomain);
    }

    private List<DictData> findItemsByType(String dictType) {
        return dataMapper.selectList(Wrappers.<DictDataEntity>lambdaQuery()
                        .eq(DictDataEntity::getDictType, dictType)
                        .orderByAsc(DictDataEntity::getOrderNum))
                .stream().map(this::toDomain).toList();
    }

    private DictTypeEntity toEntity(DictType t) {
        DictTypeEntity e = new DictTypeEntity();
        e.setDictType(t.getDictType());
        e.setDictName(t.getDictName());
        e.setStatus(t.getStatus().name());
        e.setRemark(t.getRemark());
        return e;
    }

    private DictType toDomain(DictTypeEntity e) {
        return new DictType(e.getDictType(), e.getDictName(),
                DictStatus.of(e.getStatus()), e.getRemark());
    }

    private DictDataEntity toEntity(DictData d) {
        DictDataEntity e = new DictDataEntity();
        e.setDictCode(d.getDictCode());
        e.setDictType(d.getDictType());
        e.setDictLabel(d.getDictLabel());
        e.setDictValue(d.getDictValue());
        e.setOrderNum(d.getOrderNum());
        e.setIsDefault(d.isDefault());
        e.setStatus(d.getStatus().name());
        e.setRemark(d.getRemark());
        return e;
    }

    private DictData toDomain(DictDataEntity e) {
        return new DictData(e.getDictCode(), e.getDictType(), e.getDictLabel(), e.getDictValue(),
                e.getOrderNum() == null ? 0 : e.getOrderNum(),
                Boolean.TRUE.equals(e.getIsDefault()), DictStatus.of(e.getStatus()), e.getRemark());
    }
}
