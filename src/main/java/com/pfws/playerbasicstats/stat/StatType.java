package com.pfws.playerbasicstats.stat;

/**
 * 属性类型枚举
 */
public enum StatType {
    HEALTH("health"),
    COMBAT_INSTINCT("combatInstinct"),
    LEG_TRAINING("legTraining");

    private final String id;

    StatType(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public static StatType fromId(String id) {
        for (StatType type : values()) {
            if (type.id.equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }

    public static String[] allIds() {
        StatType[] values = values();
        String[] ids = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            ids[i] = values[i].id;
        }
        return ids;
    }
}