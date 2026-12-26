package ru.pathofimmortality.cultivation;

import net.minecraft.nbt.CompoundNBT;

/** Персональный прогресс культиватора. Все значения сохраняются в NBT игрока. */
public class CultivatorData {
    private CultivationRealm realm = CultivationRealm.MORTAL;
    private int stage = 1;
    private int qi = 0;
    private int maxQi = 100;
    private int lifetimeDays = 36500;
    private int maxLifetimeDays = 36500;
    private int lifetimeTickProgress = 0;
    private int openMeridians = 1;
    private int damagedMeridians = 0;
    private String spiritualRoot = "Обычный духовный корень";
    private String rootElement = "Дерево";
    private String pathAffinity = "";
    private String primaryPath = "";
    private String secondaryPath = "";
    private String unlockedPaths = "";
    private int pathMastery = 0;
    private int daoInsight = 0;
    private boolean meditating = false;
    private boolean tribulationActive = false;
    private int tribulationTicks = 0;
    private int tribulationStrikes = 0;
    private double tribulationX = 0, tribulationY = 0, tribulationZ = 0;
    private double nextLightningX = 0, nextLightningY = 0, nextLightningZ = 0;
    private int dodgeCooldown = 0;
    private int cloudStepCooldown = 0;
    private int spiritualPalmCooldown = 0;
    private int qiShieldCooldown = 0;
    private int weaponAbilityCooldown = 0;

    public CultivationRealm getRealm() { return realm; }
    public int getStage() { return stage; }
    public int getQi() { return qi; }
    public int getMaxQi() { return maxQi; }
    public int getLifetimeDays() { return lifetimeDays; }
    public int getMaxLifetimeDays() { return maxLifetimeDays; }
    public int getLifetimeTickProgress() { return lifetimeTickProgress; }
    public int getOpenMeridians() { return openMeridians; }
    public int getDamagedMeridians() { return damagedMeridians; }
    public String getSpiritualRoot() { return spiritualRoot + " (" + rootElement + ")"; }
    public String getRootElement() { return rootElement; }
    public String getPathAffinity() { return pathAffinity; }
    public String getPrimaryPath() { return primaryPath; }
    public String getSecondaryPath() { return secondaryPath; }
    public int getPathMastery() { return pathMastery; }
    public int getDaoInsight() { return daoInsight; }
    public String getUnlockedPaths() { return unlockedPaths; }
    public boolean hasPrimaryPath() { return !primaryPath.isEmpty(); }

    public boolean isPathUnlocked(String id) {
        CultivationPath path = CultivationPath.byId(id);
        return path != null && (!path.isHidden() || ("," + unlockedPaths + ",").contains("," + id + ","));
    }

    public boolean unlockHiddenPath(String id) {
        CultivationPath path = CultivationPath.byId(id);
        if (path == null || !path.isHidden() || isPathUnlocked(id)) return false;
        unlockedPaths = unlockedPaths.isEmpty() ? id : unlockedPaths + "," + id;
        return true;
    }

    public boolean choosePrimaryPath(String id) {
        CultivationPath path = CultivationPath.byId(id);
        if (path == null || !isPathUnlocked(id) || !primaryPath.isEmpty()) return false;
        primaryPath = path.getId();
        pathMastery = pathAffinity.equals(primaryPath) ? 5 : 0;
        return true;
    }

    public boolean learnSecondaryPath(String id) {
        CultivationPath path = CultivationPath.byId(id);
        if (primaryPath.isEmpty() || !secondaryPath.isEmpty() || path == null
                || !isPathUnlocked(id) || CultivationPath.compatibility(primaryPath, id) < 0) return false;
        secondaryPath = path.getId();
        return true;
    }

    public void addPathMastery(int amount) {
        if (amount > 0 && !primaryPath.isEmpty()) pathMastery = Math.min(1000, pathMastery + amount);
    }

    public void addDaoInsight(int amount) {
        if (amount > 0) daoInsight = Math.min(1000, daoInsight + amount);
    }

    private void recordTechniquePractice(String technique) {
        boolean practiced = ("cloud_step".equals(technique)
                    && (followsPath("sword") || followsPath("space_time")))
                || ("spiritual_palm".equals(technique)
                    && (followsPath("sword") || followsPath("elemental") || followsPath("demonic")))
                || ("qi_shield".equals(technique)
                    && (followsPath("body") || followsPath("formation") || followsPath("spirit")));
        if (practiced) addPathMastery(1);
    }

    public void recordMeditationPractice() {
        if (followsPath("alchemy") || followsPath("spirit")) addPathMastery(1);
    }
    public boolean isMeditating() { return meditating; }
    public boolean isTribulationActive() { return tribulationActive; }
    public int getTribulationTicks() { return tribulationTicks; }
    public int getTribulationStrikes() { return tribulationStrikes; }
    public int getDodgeCooldown() { return dodgeCooldown; }
    public int getCloudStepCooldown() { return cloudStepCooldown; }
    public int getSpiritualPalmCooldown() { return spiritualPalmCooldown; }
    public int getQiShieldCooldown() { return qiShieldCooldown; }
    public int getWeaponAbilityCooldown() { return weaponAbilityCooldown; }

    /**
     * Игровой год жизни проходит за 365 Minecraft-дней.
     * Возвращает true только в тот тик, когда уменьшился запас дней.
     */
    public boolean tickLifetime() {
        if (lifetimeDays <= 0) return false;
        lifetimeTickProgress++;
        if (lifetimeTickProgress < 24000) return false;
        lifetimeTickProgress = 0;
        lifetimeDays--;
        return true;
    }

    /** Продление жизни для будущих пилюль, наследий и наград. */
    public void extendLifetime(int days) {
        if (days <= 0) return;
        lifetimeDays = (int) Math.min(1000000L, (long) lifetimeDays + days);
        maxLifetimeDays = (int) Math.min(1000000L, (long) maxLifetimeDays + days);
    }

    /** Уменьшает таймеры боевых техник на один серверный тик. */
    public void tickTechniqueCooldowns() {
        if (cloudStepCooldown > 0) cloudStepCooldown--;
        if (spiritualPalmCooldown > 0) spiritualPalmCooldown--;
        if (qiShieldCooldown > 0) qiShieldCooldown--;
        if (weaponAbilityCooldown > 0) weaponAbilityCooldown--;
    }

    public boolean tryUseWeaponAbility(int qiCost, int cooldownTicks, int requiredRealmOrdinal) {
        if (tribulationActive || weaponAbilityCooldown > 0 || realm.ordinal() < requiredRealmOrdinal
                || qi < getTechniqueQiCost(qiCost, "weapon_ability")) return false;
        spendQi(getTechniqueQiCost(qiCost, "weapon_ability"));
        weaponAbilityCooldown = Math.max(1, cooldownTicks);
        meditating = false;
        if (!primaryPath.isEmpty()) addPathMastery(1);
        return true;
    }

    public boolean tryUseCloudStep() {
        int cost = getTechniqueQiCost(20, "cloud_step");
        if (qi < cost || cloudStepCooldown > 0 || tribulationActive) return false;
        spendQi(cost);
        cloudStepCooldown = followsPath("space_time") ? 50 : 60;
        recordTechniquePractice("cloud_step");
        meditating = false;
        return true;
    }

    public boolean tryUseSpiritualPalm() {
        int cost = getTechniqueQiCost(25, "spiritual_palm");
        if (qi < cost || spiritualPalmCooldown > 0 || tribulationActive) return false;
        spendQi(cost);
        spiritualPalmCooldown = 50;
        recordTechniquePractice("spiritual_palm");
        meditating = false;
        return true;
    }

    public boolean tryUseQiShield() {
        int cost = getTechniqueQiCost(30, "qi_shield");
        if (qi < cost || qiShieldCooldown > 0 || tribulationActive) return false;
        spendQi(cost);
        qiShieldCooldown = 200;
        recordTechniquePractice("qi_shield");
        meditating = false;
        return true;
    }

    public int getRequiredQi() {
        return Math.max(10, realm.getBreakthroughQi() * (stage == 9 ? 10 : stage + 1) / 10);
    }

    public boolean canBreakthrough() {
        return !tribulationActive && qi >= maxQi && (realm.hasNext() || stage < 9);
    }

    public void beginTribulation(double x, double y, double z) {
        if (!canBreakthrough()) return;
        meditating = false;
        tribulationActive = true;
        tribulationTicks = 0;
        tribulationStrikes = 0;
        tribulationX = x;
        tribulationY = y;
        tribulationZ = z;
    }

    public void advanceTribulationTick() {
        if (tribulationActive) tribulationTicks++;
    }

    public void recordTribulationStrike() {
        if (tribulationActive && tribulationStrikes < 3) tribulationStrikes++;
    }

    public void endTribulation() {
        tribulationActive = false;
        tribulationTicks = 0;
        tribulationStrikes = 0;
    }

    public void failTribulation() {
        if (!tribulationActive) return;
        spendQi(Math.max(1, qi / 3));
        int damage = Math.min(3, 1 + tribulationStrikes / 2);
        for (int i = 0; i < damage; i++) damageMeridian();
        endTribulation();
    }

    public double getTribulationX() { return tribulationX; }
    public double getTribulationY() { return tribulationY; }
    public double getTribulationZ() { return tribulationZ; }

    /** Сохраняет точку следующего удара после появления предупреждающей метки. */
    public void setNextLightningPosition(double x, double y, double z) {
        nextLightningX = x;
        nextLightningY = y;
        nextLightningZ = z;
    }
    public double getNextLightningX() { return nextLightningX; }
    public double getNextLightningY() { return nextLightningY; }
    public double getNextLightningZ() { return nextLightningZ; }

    private boolean followsPath(String id) {
        return id.equals(primaryPath) || id.equals(secondaryPath);
    }

    public int getTechniqueQiCost(int baseCost, String technique) {
        int discount = followsPath("alchemy") ? 2 : 0;
        if ("cloud_step".equals(technique) && followsPath("sword")) discount += 3;
        if ("qi_shield".equals(technique) && followsPath("body")) discount += 5;
        if ("spiritual_palm".equals(technique) && followsPath("demonic")) discount += 2;
        return Math.max(1, baseCost - discount);
    }

    public double getCloudStepDistanceMultiplier() {
        return followsPath("space_time") ? 1.35D : followsPath("sword") ? 1.15D : 1.0D;
    }

    public float getSpiritualPalmDamageBonus() {
        return followsPath("elemental") ? 1.5F : followsPath("sword") ? 1.0F
                : followsPath("demonic") ? 1.25F : 0.0F;
    }

    public int getQiShieldDurationTicks() {
        return 100 + (followsPath("body") ? 60 : followsPath("formation") ? 80
                : followsPath("spirit") ? 30 : 0);
    }

    public int getMeditationGain() {
        int base = spiritualRoot.contains("Небесный") ? 5
                : spiritualRoot.contains("Высший") ? 3
                : spiritualRoot.contains("Средний") ? 2 : 1;
        if (followsPath("alchemy") || followsPath("spirit")) base++;
        return Math.max(1, base - Math.min(3, damagedMeridians / 3));
    }

    public void setMeditating(boolean value) { meditating = value; }

    public boolean tryStartDodge() {
        if (dodgeCooldown > 0) return false;
        dodgeCooldown = 20;
        return true;
    }

    public void tickDodgeCooldown() {
        if (dodgeCooldown > 0) dodgeCooldown--;
    }

    public void addQi(int amount) {
        if (amount > 0) qi = Math.min(maxQi, qi + amount);
    }

    public void setQi(int amount) {
        qi = Math.max(0, Math.min(maxQi, amount));
    }

    public void spendQi(int amount) {
        if (amount > 0) qi = Math.max(0, qi - amount);
    }

    public void setSpiritualRoot(String value) {
        if (value != null && !value.trim().isEmpty()) spiritualRoot = value;
    }

    public void initializeRoot(java.util.UUID playerId) {
        if ("Обычный духовный корень".equals(spiritualRoot)) {
            int roll = Math.floorMod(playerId.hashCode(), 100);
            String[] elements = new String[] {"Дерево", "Огонь", "Земля", "Металл", "Вода"};
            rootElement = elements[Math.floorMod(playerId.hashCode() * 31, elements.length)];
            if (roll < 3) spiritualRoot = "Небесный духовный корень";
            else if (roll < 15) spiritualRoot = "Высший духовный корень";
            else if (roll < 45) spiritualRoot = "Средний духовный корень";
            else spiritualRoot = "Обычный духовный корень";
        }
        if (pathAffinity == null || pathAffinity.isEmpty()) {
            String[] ids = {"sword", "body", "elemental", "alchemy", "formation", "spirit", "space_time", "demonic"};
            int elementBias = "Металл".equals(rootElement) ? 0 : "Земля".equals(rootElement) ? 1
                    : "Огонь".equals(rootElement) ? 2 : "Дерево".equals(rootElement) ? 3 : 5;
            int roll = Math.floorMod(playerId.hashCode() ^ (playerId.hashCode() >>> 16), 100);
            pathAffinity = ids[roll < 55 ? elementBias : Math.floorMod(roll, ids.length)];
        }
    }

    public void setDamagedMeridians(int value) {
        damagedMeridians = Math.max(0, Math.min(12, value));
        openMeridians = Math.max(0, Math.min(openMeridians, 12 - damagedMeridians));
    }

    public boolean repairMeridian() {
        if (damagedMeridians <= 0) return false;
        damagedMeridians--;
        openMeridians = Math.min(12 - damagedMeridians, openMeridians + 1);
        return true;
    }

    public void damageMeridian() {
        if (openMeridians <= 0 || damagedMeridians >= 12) return;
        openMeridians--;
        damagedMeridians++;
    }

    public boolean breakthrough() {
        if (!canBreakthrough()) return false;
        spendQi(getRequiredQi());
        if (stage < 9) {
            stage++;
            maxQi = Math.min(1000000, maxQi + 40);
            openMeridians = Math.min(12 - damagedMeridians, openMeridians + 1);
        } else if (realm.hasNext()) {
            realm = realm.next();
            stage = 1;
            maxQi = Math.min(1000000, maxQi + 250);
            extendLifetime(365);
            openMeridians = Math.min(12 - damagedMeridians, openMeridians + 1);
        } else {
            return false;
        }
        if (!primaryPath.isEmpty()) addPathMastery(1);
        addDaoInsight(1);
        return true;
    }

    public CompoundNBT serializeNBT() {
        CompoundNBT tag = new CompoundNBT();
        tag.putString("Realm", realm.name());
        tag.putInt("Stage", stage);
        tag.putInt("Qi", qi);
        tag.putInt("MaxQi", maxQi);
        tag.putInt("LifetimeDays", lifetimeDays);
        tag.putInt("MaxLifetimeDays", maxLifetimeDays);
        tag.putInt("LifetimeTickProgress", lifetimeTickProgress);
        tag.putInt("OpenMeridians", openMeridians);
        tag.putInt("DamagedMeridians", damagedMeridians);
        tag.putString("SpiritualRoot", spiritualRoot);
        tag.putString("RootElement", rootElement);
        tag.putString("PathAffinity", pathAffinity);
        tag.putString("PrimaryPath", primaryPath);
        tag.putString("SecondaryPath", secondaryPath);
        tag.putString("UnlockedPaths", unlockedPaths);
        tag.putInt("PathMastery", pathMastery);
        tag.putInt("DaoInsight", daoInsight);
        tag.putBoolean("Meditating", meditating);
        tag.putBoolean("TribulationActive", tribulationActive);
        tag.putInt("TribulationTicks", tribulationTicks);
        tag.putInt("TribulationStrikes", tribulationStrikes);
        tag.putDouble("TribulationX", tribulationX);
        tag.putDouble("TribulationY", tribulationY);
        tag.putDouble("TribulationZ", tribulationZ);
        tag.putDouble("NextLightningX", nextLightningX);
        tag.putDouble("NextLightningY", nextLightningY);
        tag.putDouble("NextLightningZ", nextLightningZ);
        tag.putInt("DodgeCooldown", dodgeCooldown);
        tag.putInt("CloudStepCooldown", cloudStepCooldown);
        tag.putInt("SpiritualPalmCooldown", spiritualPalmCooldown);
        tag.putInt("QiShieldCooldown", qiShieldCooldown);
        tag.putInt("WeaponAbilityCooldown", weaponAbilityCooldown);
        return tag;
    }

    public void deserializeNBT(CompoundNBT tag) {
        try {
            realm = CultivationRealm.valueOf(tag.getString("Realm"));
        } catch (IllegalArgumentException ignored) {
            realm = CultivationRealm.MORTAL;
        }
        stage = Math.max(1, Math.min(9, tag.getInt("Stage")));
        maxQi = Math.max(100, tag.getInt("MaxQi"));
        qi = Math.max(0, Math.min(maxQi, tag.getInt("Qi")));
        lifetimeDays = Math.max(0, tag.contains("LifetimeDays") ? tag.getInt("LifetimeDays") : 36500);
        maxLifetimeDays = Math.max(lifetimeDays, tag.contains("MaxLifetimeDays") ? tag.getInt("MaxLifetimeDays") : 36500);
        lifetimeTickProgress = Math.max(0, Math.min(23999, tag.getInt("LifetimeTickProgress")));
        damagedMeridians = Math.max(0, Math.min(12, tag.getInt("DamagedMeridians")));
        openMeridians = Math.max(0, Math.min(12 - damagedMeridians,
                tag.contains("OpenMeridians") ? tag.getInt("OpenMeridians") : 1));
        spiritualRoot = tag.contains("SpiritualRoot")
                ? tag.getString("SpiritualRoot") : "Обычный духовный корень";
        rootElement = tag.contains("RootElement") ? tag.getString("RootElement") : "Дерево";
        pathAffinity = tag.contains("PathAffinity") ? tag.getString("PathAffinity") : "";
        primaryPath = tag.getString("PrimaryPath");
        secondaryPath = tag.getString("SecondaryPath");
        unlockedPaths = tag.getString("UnlockedPaths");
        pathMastery = Math.max(0, Math.min(1000, tag.getInt("PathMastery")));
        daoInsight = Math.max(0, Math.min(1000, tag.getInt("DaoInsight")));
        meditating = tag.getBoolean("Meditating");
        tribulationActive = tag.getBoolean("TribulationActive");
        tribulationTicks = Math.max(0, tag.getInt("TribulationTicks"));
        tribulationStrikes = Math.max(0, Math.min(3, tag.getInt("TribulationStrikes")));
        tribulationX = tag.getDouble("TribulationX");
        tribulationY = tag.getDouble("TribulationY");
        tribulationZ = tag.getDouble("TribulationZ");
        nextLightningX = tag.getDouble("NextLightningX");
        nextLightningY = tag.getDouble("NextLightningY");
        nextLightningZ = tag.getDouble("NextLightningZ");
        dodgeCooldown = Math.max(0, tag.getInt("DodgeCooldown"));
        cloudStepCooldown = Math.max(0, tag.getInt("CloudStepCooldown"));
        spiritualPalmCooldown = Math.max(0, tag.getInt("SpiritualPalmCooldown"));
        qiShieldCooldown = Math.max(0, tag.getInt("QiShieldCooldown"));
        weaponAbilityCooldown = Math.max(0, tag.getInt("WeaponAbilityCooldown"));
    }

    public void copyFrom(CultivatorData other) {
        realm = other.realm;
        stage = other.stage;
        qi = other.qi;
        maxQi = other.maxQi;
        lifetimeDays = other.lifetimeDays;
        maxLifetimeDays = other.maxLifetimeDays;
        lifetimeTickProgress = other.lifetimeTickProgress;
        openMeridians = other.openMeridians;
        damagedMeridians = other.damagedMeridians;
        spiritualRoot = other.spiritualRoot;
        rootElement = other.rootElement;
        pathAffinity = other.pathAffinity;
        primaryPath = other.primaryPath;
        secondaryPath = other.secondaryPath;
        unlockedPaths = other.unlockedPaths;
        pathMastery = other.pathMastery;
        daoInsight = other.daoInsight;
        meditating = other.meditating;
        tribulationActive = other.tribulationActive;
        tribulationTicks = other.tribulationTicks;
        tribulationStrikes = other.tribulationStrikes;
        tribulationX = other.tribulationX;
        tribulationY = other.tribulationY;
        tribulationZ = other.tribulationZ;
        nextLightningX = other.nextLightningX;
        nextLightningY = other.nextLightningY;
        nextLightningZ = other.nextLightningZ;
        dodgeCooldown = other.dodgeCooldown;
        cloudStepCooldown = other.cloudStepCooldown;
        spiritualPalmCooldown = other.spiritualPalmCooldown;
        qiShieldCooldown = other.qiShieldCooldown;
        weaponAbilityCooldown = other.weaponAbilityCooldown;
    }
}
