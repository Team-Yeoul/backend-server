package com.example.metame_backend.global.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * 한국 표준시(KST) 기준 날짜 처리 유틸.
 *
 * 저장 규칙: 트리거의 created_at은 UTC 로컬 시각으로 저장한다(MetacogTriggerEntity).
 * UTC에는 DST가 없어서 한 시각이 하나의 값으로만 표현되므로 시간대 모호성이 없다.
 * 서버의 기본 시간대(JVM)는 이 변환에 영향을 주지 않는다.
 */
public final class KstTime {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    /** created_at 등 저장 시각의 시간대 */
    public static final ZoneOffset STORAGE = ZoneOffset.UTC;

    private KstTime() {}

    /** Clock이 가리키는 순간의 KST 날짜 */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(KST));
    }

    /** KST 날짜의 00:00을 저장 시간대(UTC) 로컬 시각으로 변환한다. */
    public static LocalDateTime storedStartOfDay(LocalDate kstDate) {
        return kstDate.atStartOfDay(KST).withZoneSameInstant(STORAGE).toLocalDateTime();
    }

    /** KST 로컬 시각(테스트·입력용)을 저장 시간대(UTC) 로컬 시각으로 변환한다. */
    public static LocalDateTime storedFromKst(LocalDateTime kstLocal) {
        return kstLocal.atZone(KST).withZoneSameInstant(STORAGE).toLocalDateTime();
    }

    /** 저장된 UTC 로컬 시각을 KST 로컬 시각으로 변환한다. null은 null을 돌려준다. */
    public static LocalDateTime toKst(LocalDateTime stored) {
        if (stored == null) {
            return null;
        }
        return stored.atOffset(STORAGE).atZoneSameInstant(KST).toLocalDateTime();
    }
}
