package com.anchoros.search;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 全局搜索 GET /api/search?q=关键词&modules=a,b&limit=5
 */
@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public ApiResponse<SearchService.SearchResult> search(
            @RequestParam("q") String q,
            @RequestParam(value = "modules", required = false) String modules,
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        Set<String> moduleSet = new LinkedHashSet<>();
        if (modules != null && !modules.isBlank()) {
            Arrays.stream(modules.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(moduleSet::add);
        }
        return ApiResponse.ok(searchService.search(q, moduleSet, limit));
    }

    /** 可搜索的模块清单（前端过滤器使用）。 */
    @GetMapping("/modules")
    public ApiResponse<List<ModuleInfo>> modules() {
        return ApiResponse.ok(searchService.sources().stream()
                .map(s -> new ModuleInfo(s.key(), s.label())).toList());
    }

    public record ModuleInfo(String key, String label) {
    }
}
