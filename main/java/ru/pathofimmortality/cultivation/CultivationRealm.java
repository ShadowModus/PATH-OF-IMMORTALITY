package ru.pathofimmortality.cultivation;
/** Основные царства культивации. Порядок enum задаёт порядок прогрессии. */
public enum CultivationRealm {
    MORTAL("Смертный", 100), BODY_TEMPERING("Закалка тела", 250), QI_GATHERING("Сбор Ци", 500),
    FOUNDATION_ESTABLISHMENT("Основание фундамента", 900), GOLDEN_CORE("Золотое ядро", 1500),
    NASCENT_SOUL("Зарождение души", 2400), SPIRIT_TRANSFORMATION("Преображение духа", 3600),
    VOID_REFINEMENT("Закалка пустоты", 5200), BODY_INTEGRATION("Слияние с Дао", 7500),
    MAHAYANA("Великое совершенство", 10000), TRIBULATION_TRANSCENDENCE("Преодоление небесной кары", 14000),
    IMMORTAL("Истинный бессмертный", 20000), GOLDEN_IMMORTAL("Золотой бессмертный", 30000),
    IMMORTAL_KING("Король бессмертных", 45000), IMMORTAL_EMPEROR("Император бессмертных", 65000);
    private final String displayName; private final int breakthroughQi;
    CultivationRealm(String displayName, int breakthroughQi) { this.displayName = displayName; this.breakthroughQi = breakthroughQi; }
    public String getDisplayName() { return displayName; }
    public int getBreakthroughQi() { return breakthroughQi; }
    public CultivationRealm next() { int n = ordinal() + 1; return n < values().length ? values()[n] : this; }
    public boolean hasNext() { return ordinal() < values().length - 1; }
}
