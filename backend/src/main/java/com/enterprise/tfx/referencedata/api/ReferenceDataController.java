package com.enterprise.tfx.referencedata.api;

import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import com.enterprise.tfx.referencedata.application.BookResponse;
import com.enterprise.tfx.referencedata.application.BookStpConfigService;
import com.enterprise.tfx.referencedata.application.CounterpartyResponse;
import com.enterprise.tfx.referencedata.application.CurrencyPairResponse;
import com.enterprise.tfx.referencedata.application.CurrencyResponse;
import com.enterprise.tfx.referencedata.application.HolidayResponse;
import com.enterprise.tfx.referencedata.application.ReferenceDataQueryService;
import com.enterprise.tfx.referencedata.application.SpotDateResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reference-data")
@Validated
public class ReferenceDataController {

    private final ReferenceDataQueryService queryService;
    private final BookStpConfigService bookStpConfigService;
    private final CurrentUserProvider currentUserProvider;

    public ReferenceDataController(
            ReferenceDataQueryService queryService,
            BookStpConfigService bookStpConfigService,
            CurrentUserProvider currentUserProvider
    ) {
        this.queryService = queryService;
        this.bookStpConfigService = bookStpConfigService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/currencies")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<CurrencyResponse>> listCurrencies() {
        return ResponseEntity.ok(queryService.listActiveCurrencies());
    }

    @GetMapping("/currency-pairs")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<CurrencyPairResponse>> listCurrencyPairs() {
        return ResponseEntity.ok(queryService.listActiveCurrencyPairs());
    }

    @GetMapping("/counterparties")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<PageResponse<CounterpartyResponse>> listCounterparties(
            @RequestParam(required = false) @Size(max = 64) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(queryService.listActiveCounterparties(query, page, size));
    }

    @GetMapping("/books")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<BookResponse>> listBooks() {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(queryService.listAccessibleBooks(currentUser));
    }

    @PatchMapping("/books/{bookId}/stp-config")
    @PreAuthorize("hasAuthority('BOOK_STP_UPDATE')")
    public ResponseEntity<BookResponse> updateBookStpConfig(
            @PathVariable UUID bookId,
            @Valid @RequestBody UpdateBookStpConfigRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        BigDecimal maxAmount = request.stpMaxAmountVnd() == null
                ? null
                : new BigDecimal(request.stpMaxAmountVnd());
        BookResponse updated = bookStpConfigService.updateBookStpConfig(
                currentUser,
                bookId,
                request.stpEnabled(),
                maxAmount,
                request.expectedVersion()
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/holidays")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<HolidayResponse>> listHolidays(
            @RequestParam(required = false)
            @Pattern(regexp = "^[A-Z]{3}$", message = "currencyCode must be a 3-letter uppercase ISO 4217 code")
            String currencyCode,
            @RequestParam(required = false)
            @Min(2020) @Max(2100)
            Integer year
    ) {
        return ResponseEntity.ok(queryService.listHolidays(currencyCode, year));
    }

    @GetMapping("/spot-date")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<SpotDateResponse> calculateSpotDate(
            @RequestParam
            @Pattern(regexp = "^[A-Z]{3}/[A-Z]{3}$", message = "currencyPair must follow BASE/QUOTE format (e.g. USD/VND)")
            String currencyPair,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate tradeDate
    ) {
        return ResponseEntity.ok(queryService.calculateSpotDate(currencyPair, tradeDate));
    }
}
