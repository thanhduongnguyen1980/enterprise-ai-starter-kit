package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskLookupPort;
import com.enterprise.tfx.common.security.DeskReference;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.enterprise.tfx.referencedata.domain.BusinessDayCalculator;
import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.domain.RollConvention;
import com.enterprise.tfx.referencedata.infrastructure.BookRepository;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyPairRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyRepository;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public query service & cross-module port for Reference Data (V5, ADR-0001, ADR-0008).
 * Enforces Desk-level filtering on trading books for Front Office roles via {@link DeskScopeGuard}.
 */
@Service
@Transactional(readOnly = true)
public class ReferenceDataQueryService {

    public static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String[] GLOBAL_BOOK_READ_AUTHORITIES = {
            "FX_DEAL_GLOBAL_READ",
            "BOOK_STP_UPDATE",
            "REF_DATA_CREATE",
            "REF_DATA_UPDATE"
    };

    private final CurrencyRepository currencyRepository;
    private final CurrencyPairRepository currencyPairRepository;
    private final BookRepository bookRepository;
    private final CounterpartyRepository counterpartyRepository;
    private final HolidayCalendarRepository holidayCalendarRepository;
    private final DeskLookupPort deskLookupPort;
    private final DeskScopeGuard deskScopeGuard;
    private final Clock clock;
    private final BusinessDayCalculator businessDayCalculator = new BusinessDayCalculator();

    public ReferenceDataQueryService(
            CurrencyRepository currencyRepository,
            CurrencyPairRepository currencyPairRepository,
            BookRepository bookRepository,
            CounterpartyRepository counterpartyRepository,
            HolidayCalendarRepository holidayCalendarRepository,
            DeskLookupPort deskLookupPort,
            DeskScopeGuard deskScopeGuard,
            Clock clock
    ) {
        this.currencyRepository = currencyRepository;
        this.currencyPairRepository = currencyPairRepository;
        this.bookRepository = bookRepository;
        this.counterpartyRepository = counterpartyRepository;
        this.holidayCalendarRepository = holidayCalendarRepository;
        this.deskLookupPort = deskLookupPort;
        this.deskScopeGuard = deskScopeGuard;
        this.clock = clock;
    }

    public List<CurrencyResponse> listActiveCurrencies() {
        return listCurrencies(false);
    }

    public List<CurrencyResponse> listCurrencies(boolean includeInactive) {
        List<CurrencyEntity> entities = includeInactive
                ? currencyRepository.findAllByOrderByCodeAsc()
                : currencyRepository.findAllActive();
        return entities.stream()
                .map(CurrencyResponse::from)
                .toList();
    }

    public List<CurrencyPairResponse> listActiveCurrencyPairs() {
        return listCurrencyPairs(false);
    }

    public List<CurrencyPairResponse> listCurrencyPairs(boolean includeInactive) {
        List<CurrencyPairEntity> entities = includeInactive
                ? currencyPairRepository.findAllByOrderBySymbolAsc()
                : currencyPairRepository.findAllActive();
        return entities.stream()
                .map(CurrencyPairResponse::from)
                .toList();
    }

    public PageResponse<CounterpartyResponse> listActiveCounterparties(String query, int page, int size) {
        return listCounterparties(query, page, size, false);
    }

    public PageResponse<CounterpartyResponse> listCounterparties(
            String query,
            int page,
            int size,
            boolean includeInactive
    ) {
        Page<CounterpartyResponse> result = counterpartyRepository
                .search(query, includeInactive, PageRequest.of(page, size))
                .map(CounterpartyResponse::from);
        return PageResponse.from(result);
    }

    public List<BookResponse> listAccessibleBooks(AuthenticatedUser currentUser) {
        Optional<Set<UUID>> deskFilter = deskScopeGuard.resolveReadDeskFilter(
                currentUser, GLOBAL_BOOK_READ_AUTHORITIES
        );
        List<BookEntity> books;
        if (deskFilter.isEmpty()) {
            books = bookRepository.findAllActive();
        } else {
            Set<UUID> allowedDesks = deskFilter.get();
            if (allowedDesks.isEmpty()) {
                return List.of();
            }
            books = bookRepository.findActiveByDeskIds(allowedDesks);
        }
        return books.stream().map(BookResponse::from).toList();
    }

    public List<HolidayResponse> listHolidays(String currencyCode, Integer year) {
        return listHolidays(currencyCode, year, false);
    }

    public List<HolidayResponse> listHolidays(String currencyCode, Integer year, boolean includeInactive) {
        String normalizedCurrency = (currencyCode == null || currencyCode.isBlank())
                ? null
                : currencyCode.trim().toUpperCase(Locale.ROOT);
        LocalDate fromDate = year == null ? null : LocalDate.of(year, 1, 1);
        LocalDate toDate = year == null ? null : LocalDate.of(year, 12, 31);
        ReferenceDataStatus status = includeInactive ? null : ReferenceDataStatus.ACTIVE;
        return holidayCalendarRepository.searchHolidays(normalizedCurrency, fromDate, toDate, status).stream()
                .map(HolidayResponse::from)
                .toList();
    }

    public SpotDateResponse calculateSpotDate(String currencyPairSymbol, LocalDate requestedTradeDate) {
        String normalizedSymbol = currencyPairSymbol == null ? "" : currencyPairSymbol.trim().toUpperCase(Locale.ROOT);
        CurrencyPairEntity pair = currencyPairRepository.findActiveBySymbol(normalizedSymbol)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active currency pair not found: " + normalizedSymbol
                ));
        LocalDate tradeDate = requestedTradeDate != null
                ? requestedTradeDate
                : LocalDate.now(clock.withZone(BUSINESS_TIME_ZONE));

        Set<LocalDate> baseHolidays = holidayCalendarRepository.findHolidayDatesByCurrencyCode(pair.getBaseCurrency());
        Set<LocalDate> quoteHolidays = holidayCalendarRepository.findHolidayDatesByCurrencyCode(pair.getQuoteCurrency());
        LocalDate spotValueDate = businessDayCalculator.calculateSpotDate(
                tradeDate, pair.getSpotLagDays(), baseHolidays, quoteHolidays
        );

        return new SpotDateResponse(
                pair.getSymbol(),
                tradeDate,
                spotValueDate,
                pair.getSpotLagDays(),
                RollConvention.FOLLOWING.name()
        );
    }

    // --- Cross-module public query ports for fxdeal/ (ADR-0001 / module-dependency-matrix.md) ---

    public CurrencyPairSpec getActiveCurrencyPairSpec(String symbol) {
        String normalized = symbol == null ? "" : symbol.trim().toUpperCase(Locale.ROOT);
        CurrencyPairEntity pair = currencyPairRepository.findActiveBySymbol(normalized)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Currency pair is not active or does not exist: " + normalized,
                        List.of(new FieldValidationError("currencyPair", "must be an active currency pair"))
                ));

        CurrencyEntity base = currencyRepository.findById(pair.getBaseCurrency())
                .filter(CurrencyEntity::isActive)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Base currency is inactive: " + pair.getBaseCurrency()
                ));
        CurrencyEntity quote = currencyRepository.findById(pair.getQuoteCurrency())
                .filter(CurrencyEntity::isActive)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Quote currency is inactive: " + pair.getQuoteCurrency()
                ));

        return new CurrencyPairSpec(
                pair.getPairId(),
                pair.getSymbol(),
                pair.getBaseCurrency(),
                pair.getQuoteCurrency(),
                base.getDecimalScale(),
                quote.getDecimalScale(),
                pair.getSpotLagDays(),
                pair.getRateScale(),
                pair.getMarketReferenceRate(),
                pair.getMaxToleranceBps()
        );
    }

    public BookSpec getActiveBookSpec(UUID bookId) {
        BookEntity book = bookRepository.findActiveById(bookId)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Trading book is not active or does not exist.",
                        List.of(new FieldValidationError("bookId", "must reference an active trading book"))
                ));
        DeskReference desk = deskLookupPort.findById(book.getDeskId())
                .filter(DeskReference::isActive)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Desk owning this trading book is inactive or missing."
                ));
        return new BookSpec(
                book.getBookId(),
                desk.deskId(),
                desk.code(),
                book.getCode(),
                book.getName(),
                book.getBaseCurrency(),
                book.isStpEnabled(),
                book.getStpMaxAmountVnd()
        );
    }

    public CounterpartySpec getActiveCounterpartySpec(UUID counterpartyId) {
        CounterpartyEntity cpty = counterpartyRepository.findActiveById(counterpartyId)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Counterparty is not active or does not exist.",
                        List.of(new FieldValidationError("counterpartyId", "must reference an active counterparty"))
                ));
        return new CounterpartySpec(
                cpty.getCounterpartyId(),
                cpty.getCode(),
                cpty.getLegalName(),
                cpty.getPartyType()
        );
    }

    public Map<UUID, CounterpartySpec> getCounterpartySpecsByIds(Collection<UUID> counterpartyIds) {
        if (counterpartyIds == null || counterpartyIds.isEmpty()) {
            return Map.of();
        }
        return counterpartyRepository.findByCounterpartyIdIn(counterpartyIds).stream()
                .collect(Collectors.toMap(
                        CounterpartyEntity::getCounterpartyId,
                        cpty -> new CounterpartySpec(
                                cpty.getCounterpartyId(),
                                cpty.getCode(),
                                cpty.getLegalName(),
                                cpty.getPartyType()
                        )
                ));
    }

    public boolean isCurrencyActive(String currencyCode) {
        if (currencyCode == null || currencyCode.isBlank()) {
            return false;
        }
        String normalized = currencyCode.trim().toUpperCase(Locale.ROOT);
        return currencyRepository.findById(normalized)
                .map(CurrencyEntity::isActive)
                .orElse(false);
    }

    public void validateSpotValueDate(
            String baseCurrency,
            String quoteCurrency,
            LocalDate tradeDate,
            LocalDate valueDate
    ) {
        if (valueDate == null || tradeDate == null || valueDate.isBefore(tradeDate)) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Value date must be on or after trade date (" + tradeDate + ").",
                    List.of(new FieldValidationError("valueDate", "must be on or after tradeDate"))
            );
        }
        Set<LocalDate> baseHolidays = holidayCalendarRepository.findHolidayDatesByCurrencyCode(baseCurrency);
        Set<LocalDate> quoteHolidays = holidayCalendarRepository.findHolidayDatesByCurrencyCode(quoteCurrency);
        if (!businessDayCalculator.isValidValueDate(tradeDate, valueDate, baseHolidays, quoteHolidays)) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Value date " + valueDate + " is a weekend or holiday for " + baseCurrency + "/" + quoteCurrency + ".",
                    List.of(new FieldValidationError("valueDate", "must be a business day for both currencies"))
            );
        }
    }

    /**
     * Resolves an active VND conversion reference rate for STP exposure calculation on cross pairs.
     * Returns empty when no active {@code <currency>/VND} market reference rate exists (fail-safe to 4-eyes).
     */
    public Optional<BigDecimal> findActiveVndReferenceRate(String currencyCode) {
        if (currencyCode == null || currencyCode.isBlank()) {
            return Optional.empty();
        }
        String normalized = currencyCode.trim().toUpperCase(Locale.ROOT);
        if ("VND".equals(normalized)) {
            return Optional.of(BigDecimal.ONE);
        }
        return currencyPairRepository.findActiveBySymbol(normalized + "/VND")
                .map(CurrencyPairEntity::getMarketReferenceRate);
    }
}
