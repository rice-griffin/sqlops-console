package cn.ricegriffin.sqlops.controller;

import cn.ricegriffin.sqlops.common.ApiResponse;
import cn.ricegriffin.sqlops.datasource.DataSourceInfo;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.datasource.RegisterCommand;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/datasources")
public class DataSourceController {

    private final DataSourceRegistry registry;

    public DataSourceController(DataSourceRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    public ApiResponse<List<DataSourceInfo>> list() {
        return ApiResponse.ok(registry.list());
    }

    @PostMapping
    public ApiResponse<DataSourceInfo> register(@RequestBody RegisterCommand command) {
        return ApiResponse.ok(registry.register(command));
    }

    @PostMapping("/{name}/probe")
    public ApiResponse<Map<String, Object>> probe(@PathVariable String name) {
        return ApiResponse.ok(Map.of("datasource", name, "online", registry.probe(name)));
    }
}
