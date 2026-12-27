package edu.hebut.equipment.model;

import java.util.Map;
import java.util.Set;

public final class Constants {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_UNIT = "UNIT";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String INSTRUMENT_AVAILABLE = "AVAILABLE";
    public static final String INSTRUMENT_MAINTENANCE = "MAINTENANCE";

    public static final String REVIEW_PENDING = "PENDING";
    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String BOOKING_PENDING = "PENDING";
    public static final String BOOKING_APPROVED = "APPROVED";
    public static final String BOOKING_REJECTED = "REJECTED";
    public static final String BOOKING_CANCELLED = "CANCELLED";
    public static final String BOOKING_COMPLETED = "COMPLETED";

    public static final Map<String, String> CATEGORY_IMAGE_MAP = Map.of(
            "显微成像", "microscope",
            "光谱分析", "spectroscopy",
            "色谱质谱", "chromatography",
            "材料表征", "materials",
            "生命科学", "biology",
            "其他仪器", "other"
    );

    public static final Set<String> VALID_IMAGE_KEYS = Set.copyOf(CATEGORY_IMAGE_MAP.values());
    public static final Set<String> VALID_CAMPUSES = Set.of("北辰校区", "红桥校区");
    public static final Set<String> VALID_INSTRUMENT_STATUSES = Set.of(INSTRUMENT_AVAILABLE, INSTRUMENT_MAINTENANCE);

    private Constants() {
    }
}
