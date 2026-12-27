package com.enterprise.procurement.request.infrastructure.persistence;

import com.enterprise.procurement.request.infrastructure.persistence.mapper.RequestNumberCounterMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RequestNumberGenerator {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;
    private final RequestNumberCounterMapper mapper;

    public RequestNumberGenerator(RequestNumberCounterMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public String next() {
        LocalDate date = LocalDate.now(BUSINESS_ZONE);
        // 同一事务中更新并读取计数行，行锁持有到事务结束。
        mapper.increment(date);
        int value = mapper.current(date);
        return "PR" + date.format(DATE_FORMAT) + String.format(Locale.ROOT, "%04d", value);
    }
}