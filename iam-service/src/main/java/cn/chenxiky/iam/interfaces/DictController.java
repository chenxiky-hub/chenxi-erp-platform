package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.DictApplicationService;
import cn.chenxiky.iam.domain.model.DictData;
import cn.chenxiky.iam.domain.model.DictType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 字典接口：类型 CRUD + 数据项 CRUD + 前端选项查询。 */
@RestController
@RequestMapping("/api/dicts")
public class DictController {

    private final DictApplicationService dictApp;

    public DictController(DictApplicationService dictApp) {
        this.dictApp = dictApp;
    }

    // ===== 字典类型 =====

    @GetMapping("/types")
    @PreAuthorize("hasAuthority('PERM_system:dict:list') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> listTypes(@RequestParam(required = false) String keyword) {
        return R.ok(dictApp.listTypes(keyword).stream().map(this::typeView).toList());
    }

    @PostMapping("/types")
    @PreAuthorize("hasAuthority('PERM_system:dict:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> createType(@RequestBody Map<String, Object> body) {
        DictType type = dictApp.createType(
                (String) body.get("dictType"), (String) body.get("dictName"),
                (String) body.get("remark"));
        return R.ok(typeView(type));
    }

    @PutMapping("/types/{dictType}")
    @PreAuthorize("hasAuthority('PERM_system:dict:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> updateType(@PathVariable String dictType,
                                             @RequestBody Map<String, Object> body) {
        DictType type = dictApp.updateType(dictType,
                (String) body.get("dictName"), (String) body.get("remark"));
        return R.ok(typeView(type));
    }

    @DeleteMapping("/types/{dictType}")
    @PreAuthorize("hasAuthority('PERM_system:dict:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> deleteType(@PathVariable String dictType) {
        dictApp.deleteType(dictType);
        return R.ok(null);
    }

    // ===== 前端选项（下拉数据源） =====

    @GetMapping("/{dictType}/options")
    public R<List<Map<String, Object>>> options(@PathVariable String dictType) {
        return R.ok(dictApp.optionsOf(dictType));
    }

    // ===== 字典数据项 =====

    @GetMapping("/{dictType}/items")
    public R<List<Map<String, Object>>> listItems(@PathVariable String dictType,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(dictApp.listItems(dictType, keyword).stream().map(this::itemView).toList());
    }

    @PostMapping("/{dictType}/items")
    @PreAuthorize("hasAuthority('PERM_system:dict:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> addItem(@PathVariable String dictType,
                                          @RequestBody Map<String, Object> body) {
        DictData item = dictApp.addItem(dictType,
                (String) body.get("dictLabel"), (String) body.get("dictValue"),
                body.get("orderNum") == null ? null : ((Number) body.get("orderNum")).intValue(),
                body.get("isDefault") == null ? null : Boolean.parseBoolean(body.get("isDefault").toString()),
                (String) body.get("remark"));
        return R.ok(itemView(item));
    }

    @PutMapping("/items/{dictCode}")
    @PreAuthorize("hasAuthority('PERM_system:dict:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> updateItem(@PathVariable String dictCode,
                                             @RequestBody Map<String, Object> body) {
        DictData item = dictApp.updateItem(dictCode,
                (String) body.get("dictLabel"),
                body.get("orderNum") == null ? null : ((Number) body.get("orderNum")).intValue(),
                body.get("isDefault") == null ? null : Boolean.parseBoolean(body.get("isDefault").toString()),
                (String) body.get("remark"));
        return R.ok(itemView(item));
    }

    @DeleteMapping("/items/{dictCode}")
    @PreAuthorize("hasAuthority('PERM_system:dict:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> deleteItem(@PathVariable String dictCode) {
        dictApp.deleteItem(dictCode);
        return R.ok(null);
    }

    private Map<String, Object> typeView(DictType t) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("dictType", t.getDictType());
        view.put("dictName", t.getDictName());
        view.put("status", t.getStatus().name());
        view.put("remark", t.getRemark() == null ? "" : t.getRemark());
        view.put("itemCount", t.getItems().size());
        return view;
    }

    private Map<String, Object> itemView(DictData i) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("dictCode", i.getDictCode());
        view.put("dictType", i.getDictType());
        view.put("dictLabel", i.getDictLabel());
        view.put("dictValue", i.getDictValue());
        view.put("orderNum", i.getOrderNum());
        view.put("isDefault", i.isDefault());
        view.put("status", i.getStatus().name());
        view.put("remark", i.getRemark() == null ? "" : i.getRemark());
        return view;
    }
}
