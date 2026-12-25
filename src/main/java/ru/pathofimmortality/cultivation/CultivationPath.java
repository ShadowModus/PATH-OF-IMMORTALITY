package ru.pathofimmortality.cultivation;

/** Пути культивации. Первые восемь доступны для обычного выбора, остальные требуют наследий. */
public enum CultivationPath {
    SWORD("sword", "Путь Меча", false),
    BODY("body", "Путь Закалки Тела", false),
    ELEMENTAL("elemental", "Путь Стихий", false),
    ALCHEMY("alchemy", "Путь Алхимии", false),
    FORMATION("formation", "Путь Формаций", false),
    SPIRIT("spirit", "Путь Духа", false),
    SPACE_TIME("space_time", "Путь Пространства и Времени", false),
    DEMONIC("demonic", "Демонический Путь", false),
    BLOOD("blood", "Путь Крови", true),
    KARMA("karma", "Путь Кармы", true),
    LIFE_DEATH("life_death", "Путь Жизни и Смерти", true),
    HEAVENLY_THUNDER("heavenly_thunder", "Путь Небесного Грома", true),
    VOID("void", "Путь Пустоты", true),
    BEAST("beast", "Путь Зверя", true),
    CAUSALITY("causality", "Путь Причинности", true),
    CHAOS("chaos", "Путь Хаоса", true);

    private final String id;
    private final String displayName;
    private final boolean hidden;

    CultivationPath(String id, String displayName, boolean hidden) {
        this.id = id;
        this.displayName = displayName;
        this.hidden = hidden;
    }
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public boolean isHidden() { return hidden; }

    public static CultivationPath byId(String id) {
        if (id == null) return null;
        for (CultivationPath path : values()) if (path.id.equals(id)) return path;
        return null;
    }
    public static CultivationPath selectable(int index) {
        return index < 0 || index >= 8 ? null : values()[index];
    }

    /** Первое открытое скрытое направление, чтобы показать его в летописи. */
    public static CultivationPath firstUnlockedHidden(String unlockedPaths) {
        if (unlockedPaths == null || unlockedPaths.isEmpty()) return null;
        for (CultivationPath path : values()) {
            if (path.isHidden() && ("," + unlockedPaths + ",").contains("," + path.getId() + ",")) return path;
        }
        return null;
    }

    public static int selectableCount(String unlockedPaths) {
        int count = 0;
        for (CultivationPath path : values()) {
            if (!path.isHidden() || isListed(unlockedPaths, path.id)) count++;
        }
        return count;
    }

    public static CultivationPath selectable(int index, String unlockedPaths) {
        if (index < 0) return null;
        for (CultivationPath path : values()) {
            if (!path.isHidden() || isListed(unlockedPaths, path.id)) {
                if (index-- == 0) return path;
            }
        }
        return null;
    }

    public static int secondaryCount(String primaryId, String unlockedPaths) {
        int count = 0;
        for (CultivationPath path : values()) {
            if (isSecondaryCandidate(path, primaryId, unlockedPaths)) count++;
        }
        return count;
    }

    public static CultivationPath selectableSecondary(int index, String primaryId, String unlockedPaths) {
        if (index < 0) return null;
        for (CultivationPath path : values()) {
            if (isSecondaryCandidate(path, primaryId, unlockedPaths)) {
                if (index-- == 0) return path;
            }
        }
        return null;
    }

    private static boolean isSecondaryCandidate(CultivationPath path, String primaryId, String unlockedPaths) {
        return primaryId != null && !primaryId.isEmpty() && !path.id.equals(primaryId)
                && (!path.isHidden() || isListed(unlockedPaths, path.id))
                && compatibility(primaryId, path.id) >= 0;
    }

    private static boolean isListed(String list, String id) {
        return list != null && !list.isEmpty() && ("," + list + ",").contains("," + id + ",");
    }
    /** 2 — особенно удачное сочетание, 1 — нейтральное, -1 — конфликт основ. */
    public static int compatibility(String firstId, String secondId) {
        if (firstId == null || secondId == null || firstId.equals(secondId)) return -1;
        String a = firstId.compareTo(secondId) <= 0 ? firstId : secondId;
        String b = firstId.compareTo(secondId) <= 0 ? secondId : firstId;
        if (("elemental".equals(a) && "sword".equals(b))
                || ("space_time".equals(a) && "sword".equals(b))
                || ("body".equals(a) && "spirit".equals(b))
                || ("alchemy".equals(a) && "formation".equals(b))) return 2;
        if (("alchemy".equals(a) && "demonic".equals(b))
                || ("demonic".equals(a) && "spirit".equals(b))
                || ("demonic".equals(a) && "formation".equals(b))) return -1;
        return 1;
    }

    public static String displayName(String id) {
        CultivationPath path = byId(id);
        return path == null ? "Не определён" : path.displayName;
    }
}