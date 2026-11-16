package com.example.metame_backend.global.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 한국 표준시(KST) 기준 날짜 처리 유틸.
 *
 * 저장 규칙: JPA 감사 필드(@CreatedDate 등)는 JVM 기본 시간대의 로컬 시각으로 저장된다.
 * 따라서 KST 날짜 경계를 DB 조건으로 쓰려면 KST 시각을 JVM 기본 시간대 로컬 시각으로 변환해야 한다.
 * 응답으로 내보낼 때는 반대로 KST 로컬 시각으로 바꾼다. 서버 시간대가 무엇이든 결과가 같다.
 */
public final class KstTime {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private KstTime() {}

    /** Clock이 가리키는 순간의 KST 날짜 */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(KST));
    }

    /** KST 날짜의 00:00을 저장 시간대(JVM 기본) 로컬 시각으로 변환한다. */
    public static LocalDateTime storedStartOfDay(LocalDate kstDate) {
        return kstDate.atStartOfDay(KST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** KST 로컬 시각(테스트·입력용)을 저장 시간대 로컬 시각으로 변환한다. */
    public static LocalDateTime storedFromKst(LocalDateTime kstLocal) {
        return kstLocal.atZone(KST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** 저장된 로컬 시각을 KST 로컬 시각으로 변환한다. null은 null을 돌려준다. */
    public static LocalDateTime toKst(LocalDateTime stored) {
        if (stored == null) {
            return null;
        }
        return stored.atZone(ZoneId.systemDefault()).withZoneSameInstant(KST).toLocalDateTime();
    }
}
