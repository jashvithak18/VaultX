package com.vaultx.backend.controller;

import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.dto.SearchResultsResponse;
import com.vaultx.backend.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
@Tag(name = "Global Search Management", description = "Endpoints for query lookups across customers, accounts, and ledger events")
public class SearchController {

    private final SearchService searchService;

    @GetMapping
    @Operation(summary = "Perform global search queries", description = "Searches accounts/transactions for customers, and adds audits/fraud checks for administrators")
    public ResponseEntity<ApiResponse<SearchResultsResponse>> search(
            @RequestParam("query") String query,
            Authentication authentication,
            Principal principal
    ) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        
        SearchResultsResponse results = searchService.globalSearch(principal.getName(), query, isAdmin);
        return ResponseEntity.ok(ApiResponse.success(results, "Search completed successfully"));
    }
}
