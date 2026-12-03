package com.companywe.communitydr.api.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 수요전력 집계 규칙 (계측기 한 대의 값). 15분 수요전력은 00·15·30·45분에 시작하는 겹치지 않는 고정 구간이다 */
public final class DemandCalculator {
    private DemandCalculator() {}

    /** 15분 수요전력(kW) 하나가 뜻하는 사용량(kWh) = kW × 0.25시간 */
    private static final double HOURS_PER_15MIN = 0.25;
    private static final int SLOTS_PER_15MIN = 3;

    public record Value(LocalDateTime startAt, double valueKw) {
    }

    /** sampleCount 는 평균에 들어간 1분 값 개수 (1~5) */
    public record Average5(LocalDateTime startAt, double valueKw, int sampleCount) {
    }

    public record Peak(double maxKw, LocalDateTime maxAt, double minKw, LocalDateTime minAt, double usageKwh) {
    }

    public static LocalDateTime floor5(LocalDateTime time) {
        return floor(time, 5);
    }

    public static LocalDateTime floor15(LocalDateTime time) {
        return floor(time, 15);
    }

    private static LocalDateTime floor(LocalDateTime time, int minutes) {
        LocalDateTime minute = time.truncatedTo(ChronoUnit.MINUTES);
        return minute.minusMinutes(minute.getMinute() % minutes);
    }

    /** 1분 값 → 5분 값. 1분 값이 하나라도 있는 5분 구간마다 한 줄 (시각 순서) */
    public static List<Average5> to5min(List<Value> oneMinuteValues) {
        Map<LocalDateTime, Map<LocalDateTime, Double>> slots = group(oneMinuteValues, 5, 1);
        List<Average5> result = new ArrayList<>();
        slots.forEach((slot, values) -> result.add(new Average5(slot, average(values), values.size())));
        return result;
    }

    /** 5분 값 → 15분 수요전력. 5분 값 3개가 모두 있는 15분 구간만 만든다 (빈 값은 채우지 않는다) */
    public static List<Value> to15min(List<Value> fiveMinuteValues) {
        Map<LocalDateTime, Map<LocalDateTime, Double>> slots = group(fiveMinuteValues, 15, 5);
        List<Value> result = new ArrayList<>();
        slots.forEach((slot, values) -> {
            if (values.size() == SLOTS_PER_15MIN) result.add(new Value(slot, average(values)));
        });
        return result;
    }

    /** 15분 수요전력의 최대·최소와 사용량. 값이 같으면 먼저 나온 구간의 시각을 쓴다. 값이 없으면 null */
    public static Peak peak(List<Value> fifteenMinuteValues) {
        if (fifteenMinuteValues == null || fifteenMinuteValues.isEmpty()) return null;
        Value max = null, min = null;
        double sum = 0;
        for (Value value : fifteenMinuteValues) {
            if (max == null || value.valueKw() > max.valueKw()
                    || (value.valueKw() == max.valueKw() && value.startAt().isBefore(max.startAt()))) {
                max = value;
            }
            if (min == null || value.valueKw() < min.valueKw()
                    || (value.valueKw() == min.valueKw() && value.startAt().isBefore(min.startAt()))) {
                min = value;
            }
            sum += value.valueKw();
        }
        return new Peak(max.valueKw(), max.startAt(), min.valueKw(), min.startAt(), sum * HOURS_PER_15MIN);
    }

    /** 일별 피크를 모아 그 달의 피크로 만든다. 값이 없으면 null */
    public static Peak merge(List<Peak> peaks) {
        if (peaks == null || peaks.isEmpty()) return null;
        Peak max = null, min = null;
        double usage = 0;
        for (Peak peak : peaks) {
            if (max == null || peak.maxKw() > max.maxKw()
                    || (peak.maxKw() == max.maxKw() && isBefore(peak.maxAt(), max.maxAt()))) {
                max = peak;
            }
            if (min == null || peak.minKw() < min.minKw()
                    || (peak.minKw() == min.minKw() && isBefore(peak.minAt(), min.minAt()))) {
                min = peak;
            }
            usage += peak.usageKwh();
        }
        return new Peak(max.maxKw(), max.maxAt(), min.minKw(), min.minAt(), usage);
    }

    /** 안쪽 키가 unitMinutes 분 단위로 내린 시작 시각이라, 같은 시각이 두 번 와도 한 번만 센다 (뒤의 값을 쓴다) */
    private static Map<LocalDateTime, Map<LocalDateTime, Double>> group(List<Value> values, int slotMinutes, int unitMinutes) {
        Map<LocalDateTime, Map<LocalDateTime, Double>> slots = new TreeMap<>();
        if (values == null) return slots;
        for (Value value : values) {
            slots.computeIfAbsent(floor(value.startAt(), slotMinutes), slot -> new TreeMap<>())
                    .put(floor(value.startAt(), unitMinutes), value.valueKw());
        }
        return slots;
    }

    private static double average(Map<LocalDateTime, Double> values) {
        double sum = 0;
        for (double value : values.values()) sum += value;
        return sum / values.size();
    }

    private static boolean isBefore(LocalDateTime a, LocalDateTime b) {
        return a != null && b != null && a.isBefore(b);
    }
}
