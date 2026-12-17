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
import com.enterprise.tfx.referencedata.application.ReferenceDataCommandService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reference-data")
@Validated
public class ReferenceDataController {

    private final ReferenceDataQueryService queryService;
    private final ReferenceDataCommandService commandService;
    private final BookStpConfigService bookStpConfigService;
    private final CurrentUserProvider currentUserProvider;

    public ReferenceDataController(
            ReferenceDataQueryService queryService,
            ReferenceDataCommandService commandService,
            BookStpConfigService bookStpConfigService,
            CurrentUserProvider currentUserProvider
    ) {
        this.queryService = queryService;
        this.commandService = commandService;
        this.bookStpConfigService = bookStpConfigService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/currencies")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<CurrencyResponse>> listCurrencies(
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(queryService.listCurrencies(includeInactive));
    }

    @PostMapping("/currencies")
    @PreAuthorize("hasAuthority('REF_DATA_CREATE')")
    public ResponseEntity<CurrencyResponse> createCurrency(
            @Valid @RequestBody CreateCurrencyRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        CurrencyResponse created = commandService.createCurrency(
                currentUser,
                request.code(),
                request.name(),
                request.decimalScale(),
                request.defaultCalendarCode(),
                request.status()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/currencies/{code}")
    @PreAuthorize("hasAuthority('REF_DATA_UPDATE')")
    public ResponseEntity<CurrencyResponse> updateCurrency(
            @PathVariable
            @Pattern(regexp = "^[A-Z]{3}$", message = "code must be a 3-letter uppercase ISO 4217 code")
            String code,
            @Valid @RequestBody UpdateCurrencyRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        CurrencyResponse updated = commandService.updateCurrency(
                currentUser,
                code,
                request.name(),
                request.decimalScale(),
                request.defaultCalendarCode(),
                request.status(),
                request.expectedVersion()
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/currency-pairs")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<List<CurrencyPairResponse>> listCurrencyPairs(
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(queryService.listCurrencyPairs(includeInactive));
    }

    @PostMapping("/currency-pairs")
    @PreAuthorize("hasAuthority('REF_DATA_CREATE')")
    public ResponseEntity<CurrencyPairResponse> createCurrencyPair(
            @Valid @RequestBody CreateCurrencyPairRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        BigDecimal marketRefRate = request.marketReferenceRate() == null
                ? null
                : new BigDecimal(request.marketReferenceRate());
        CurrencyPairResponse created = commandService.createCurrencyPair(
                currentUser,
                request.baseCurrency(),
                request.quoteCurrency(),
                request.spotLagDays(),
                request.rateScale(),
                marketRefRate,
                request.maxToleranceBps(),
                request.status()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/currency-pairs/{pairId}")
    @PreAuthorize("hasAuthority('REF_DATA_UPDATE')")
    public ResponseEntity<CurrencyPairResponse> updateCurrencyPair(
            @PathVariable UUID pairId,
            @Valid @RequestBody UpdateCurrencyPairRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        BigDecimal marketRefRate = request.marketReferenceRate() == null
                ? null
                : new BigDecimal(request.marketReferenceRate());
        CurrencyPairResponse updated = commandService.updateCurrencyPair(
                currentUser,
                pairId,
                request.spotLagDays(),
                request.rateScale(),
                marketRefRate,
                request.maxToleranceBps(),
                request.status(),
                request.expectedVersion()
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/counterparties")
    @PreAuthorize("hasAuthority('REF_DATA_READ')")
    public ResponseEntity<PageResponse<CounterpartyResponse>> listCounterparties(
            @RequestParam(required = false) @Size(max = 64) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(queryService.listCounterparties(query, page, size, includeInactive));
    }

    @PostMapping("/counterparties")
    @PreAuthorize("hasAuthority('REF_DATA_CREATE')")
    public ResponseEntity<CounterpartyResponse> createCounterparty(
            @Valid @RequestBody CreateCounterpartyRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        CounterpartyResponse created = commandService.createCounterparty(
                currentUser,
                request.code(),
                request.legalName(),
                request.bicCode(),
                request.partyType(),
                request.riskRating(),
                request.status()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/counterparties/{counterpartyId}")
    @PreAuthorize("hasAuthority('REF_DATA_UPDATE')")
    public ResponseEntity<CounterpartyResponse> updateCounterparty(
            @PathVariable UUID counterpartyId,
            @Valid @RequestBody UpdateCounterpartyRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        CounterpartyResponse updated = commandService.updateCounterparty(
                currentUser,
                counterpartyId,
                request.legalName(),
                request.bicCode(),
                request.partyType(),
                request.riskRating(),
                request.status(),
                request.expectedVersion()
        );
        return ResponseEntity.ok(updated);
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
            Integer year,
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(queryService.listHolidays(currencyCode, year, includeInactive));
    }

    @PostMapping("/holidays")
    @PreAuthorize("hasAuthority('REF_DATA_CREATE')")
    public ResponseEntity<HolidayResponse> createHoliday(
            @Valid @RequestBody CreateHolidayRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        HolidayResponse created = commandService.createHoliday(
                currentUser,
                request.currencyCode(),
                request.calendarCode(),
                request.holidayDate(),
                request.holidayName(),
                request.status()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/holidays/{holidayId}")
    @PreAuthorize("hasAuthority('REF_DATA_UPDATE')")
    public ResponseEntity<HolidayResponse> updateHoliday(
            @PathVariable UUID holidayId,
            @Valid @RequestBody UpdateHolidayRequest request
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        HolidayResponse updated = commandService.updateHoliday(
                currentUser,
                holidayId,
                request.calendarCode(),
                request.holidayDate(),
                request.holidayName(),
                request.status(),
                request.expectedVersion()
        );
        return ResponseEntity.ok(updated);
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
