package ru.pathofimmortality.world;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Глобальная история древних сект. Хранится в данных главного мира. */
public class AncientSectWorldData extends WorldSavedData {
    public static final String DATA_NAME = "pathofimmortality_ancient_sects";
    private static final int DATA_VERSION = 4;
    private final List<AncientSectRecord> sects = new ArrayList<>();

    public AncientSectWorldData() { super(DATA_NAME); }

    public static AncientSectWorldData createForWorld(long seed, BlockPos spawn) {
        AncientSectWorldData data = new AncientSectWorldData();
        Random random = new Random(seed ^ 0x504F494D4D4F5254L);
        addDefault(data, new AncientSectRecord("azure_sword", "Секта Лазурного Меча",
                "Ли Цзяньсю", "Император бессмертных", "Павшая", "Эпоха Небесного Раскола",
                "Секта пала во время войны за Небесный Источник. Её последний глава запечатал главный зал, чтобы враги не завладели наследием.",
                "Наследие Лазурного Меча", "Техника Тысячи Лезвий", "Архив боевых манускриптов", spawn, random));
        addDefault(data, new AncientSectRecord("jade_lotus", "Дворец Нефритового Лотоса",
                "Шэнь Юэ", "Король бессмертных", "Скрытая", "Эпоха Тихого Цветения",
                "Дворец исчез из мира смертных после того, как его мастера открыли путь в скрытое измерение.",
                "Печать Нефритового Лотоса", "Искусство Живого Лотоса", "Сад духовных пилюль", spawn, random));
        addDefault(data, new AncientSectRecord("heaven_thunder", "Храм Небесного Грома",
                "Громовой Истинный", "Золотой бессмертный", "Запечатанная", "Эпоха Девяти Небесных Кар",
                "Храм пытался подчинить небесные молнии. После катастрофы его врата оказались запечатаны громовой печатью.",
                "Сердце Громового Неба", "Закалка Тела Небесной Молнией", "Испытательный алтарь", spawn, random));
        addDefault(data, new AncientSectRecord("void_keepers", "Орден Хранителей Пустоты",
                "Безымянный Предок", "Неизвестно", "Спящая", "Эпоха Первого Разлома",
                "Орден охранял разлом между измерениями. Его последние представители ушли в долгий сон, ожидая возвращения угрозы.",
                "Ключ Первого Разлома", "Шаг Сквозь Пустоту", "Подземное святилище", spawn, random));
        ensureMinimumDistance(data, spawn, random, 1000);
        data.markDirty();
        return data;
    }

    private static void addDefault(AncientSectWorldData data, AncientSectRecord record) {
        data.sects.add(record);
    }

    private static void ensureMinimumDistance(AncientSectWorldData data, BlockPos spawn, Random random, int minimumDistance) {
        long minimumDistanceSq = (long) minimumDistance * minimumDistance;
        for (int i = 0; i < data.sects.size(); i++) {
            AncientSectRecord current = data.sects.get(i);
            boolean valid = false;
            for (int attempt = 0; attempt < 128 && !valid; attempt++) {
                int candidateX = AncientSectRecord.alignToChunkCenter(spawn.getX() + AncientSectRecord.offset(random));
                int candidateZ = AncientSectRecord.alignToChunkCenter(spawn.getZ() + AncientSectRecord.offset(random));
                valid = true;
                for (int j = 0; j < i; j++) {
                    AncientSectRecord previous = data.sects.get(j);
                    long dx = (long) candidateX - previous.x;
                    long dz = (long) candidateZ - previous.z;
                    if (dx * dx + dz * dz < minimumDistanceSq) {
                        valid = false;
                        break;
                    }
                }
                if (valid) {
                    current.x = candidateX;
                    current.z = candidateZ;
                }
            }
            if (!valid) {
                // Детерминированный запасной вариант далеко от случайного кольца
                // и от уже размещённых владений.
                double angle = i * (Math.PI / 2.0D);
                current.x = AncientSectRecord.alignToChunkCenter(spawn.getX() + (int) (Math.cos(angle) * 9000.0D));
                current.z = AncientSectRecord.alignToChunkCenter(spawn.getZ() + (int) (Math.sin(angle) * 9000.0D));
            }
        }
    }

    public List<AncientSectRecord> getSects() {
        return Collections.unmodifiableList(sects);
    }

    public AncientSectRecord getSect(String id) {
        for (AncientSectRecord sect : sects) if (sect.id.equals(id)) return sect;
        return null;
    }

    public void markDiscovered(String id) {
        AncientSectRecord sect = getSect(id);
        if (sect != null && !sect.discovered) { sect.discovered = true; markDirty(); }
    }

    /** Регистрирует шаг индивидуального испытания наследия. */
    public int advanceInheritanceTrial(String id, UUID playerId, int pillar, int[] sequence) {
        AncientSectRecord sect = getSect(id);
        if (sect == null || sect.claimed || sequence == null || sequence.length == 0) return -2;
        String owner = playerId.toString();
        if (!owner.equals(sect.trialOwner)) {
            sect.trialOwner = owner;
            sect.trialProgress = 0;
        }
        if (sect.trialProgress >= sequence.length) return sequence.length;
        if (sequence[sect.trialProgress] != pillar) {
            sect.trialProgress = pillar == sequence[0] ? 1 : 0;
            markDirty();
            return -1;
        }
        sect.trialProgress++;
        markDirty();
        return sect.trialProgress;
    }

    public int getInheritanceTrialProgress(String id, UUID playerId) {
        AncientSectRecord sect = getSect(id);
        return sect != null && playerId.toString().equals(sect.trialOwner) ? sect.trialProgress : 0;
    }

    public boolean claimInheritance(String id, UUID playerId) {
        AncientSectRecord sect = getSect(id);
        if (sect == null || sect.claimed || sect.trialProgress < 4
                || !playerId.toString().equals(sect.trialOwner)) return false;
        sect.claimed = true;
        sect.claimedBy = playerId.toString();
        markDirty();
        return true;
    }

    @Override
    public CompoundNBT write(CompoundNBT tag) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListNBT list = new ListNBT();
        for (AncientSectRecord sect : sects) list.add(sect.save());
        tag.put("AncientSects", list);
        return tag;
    }

    @Override
    public void read(CompoundNBT tag) {
        sects.clear();
        int savedVersion = tag.getInt("DataVersion");
        ListNBT list = tag.getList("AncientSects", 10);
        for (int i = 0; i < list.size(); i++) {
            AncientSectRecord sect = AncientSectRecord.load(list.getCompound(i));
            // Версии до 3 использовали ненадёжный запуск генерации: флаг Generated
            // мог сохраниться, хотя постройка фактически не появилась. Повторно
            // разрешаем генерацию, сохраняя координаты, историю и открытия сект.
            if (savedVersion < 3) sect.generated = false;
            sects.add(sect);
        }
        if (savedVersion < DATA_VERSION) markDirty();
    }

    /** Одна историческая организация и её наследие. */
    public static class AncientSectRecord {
        public final String id, name, founder, founderRealm, status, era, history;
        public final String legacyName, lostTechnique, landmark;
        public int x, z;
        public int y;
        private boolean discovered;
        private boolean generated;
        private boolean started;
        private String trialOwner = "";
        private int trialProgress = 0;
        private boolean claimed = false;
        private String claimedBy = "";

        public AncientSectRecord(String id, String name, String founder, String founderRealm,
                                 String status, String era, String history, String legacyName,
                                 String lostTechnique, String landmark, BlockPos spawn, Random random) {
            this(id, name, founder, founderRealm, status, era, history, legacyName, lostTechnique,
                    landmark, alignToChunkCenter(spawn.getX() + offset(random)), spawn.getY(), alignToChunkCenter(spawn.getZ() + offset(random)), false, false);
        }

        private static int alignToChunkCenter(int coordinate) { return Math.floorDiv(coordinate, 16) * 16 + 8; }

        private static int offset(Random random) {
            int value = 1200 + random.nextInt(4801);
            return random.nextBoolean() ? value : -value;
        }

        private AncientSectRecord(String id, String name, String founder, String founderRealm,
                                  String status, String era, String history, String legacyName,
                                  String lostTechnique, String landmark, int x, int y, int z, boolean discovered, boolean generated) {
            this.id=id; this.name=name; this.founder=founder; this.founderRealm=founderRealm;
            this.status=status; this.era=era; this.history=history; this.legacyName=legacyName;
            this.lostTechnique=lostTechnique; this.landmark=landmark;
            this.x=x; this.y=y; this.z=z; this.discovered=discovered; this.generated=generated;
        }

        public boolean isDiscovered() { return discovered; }
        public boolean isGenerated() { return generated; }
        public boolean isClaimed() { return claimed; }
        public String getClaimedBy() { return claimedBy; }
        public void setGeneratedPosition(BlockPos position) {
            this.x = position.getX();
            this.y = position.getY();
            this.z = position.getZ();
        }
        public void markGenerated() { generated = true; }
        /** Площадка выбрана и стройка начата; нужно, чтобы продолжить после перезахода. */
        public boolean isStarted() { return started; }
        public void markStarted() { started = true; }
        public BlockPos getPosition() { return new BlockPos(x, y, z); }

        private CompoundNBT save() {
            CompoundNBT tag = new CompoundNBT();
            tag.putString("Id", id); tag.putString("Name", name); tag.putString("Founder", founder);
            tag.putString("FounderRealm", founderRealm); tag.putString("Status", status);
            tag.putString("Era", era); tag.putString("History", history); tag.putString("LegacyName", legacyName);
            tag.putString("LostTechnique", lostTechnique); tag.putString("Landmark", landmark);
            tag.putInt("X", x); tag.putInt("Y", y); tag.putInt("Z", z);
            tag.putBoolean("Discovered", discovered); tag.putBoolean("Generated", generated); tag.putBoolean("Started", started);
            tag.putString("TrialOwner", trialOwner); tag.putInt("TrialProgress", trialProgress);
            tag.putBoolean("Claimed", claimed); tag.putString("ClaimedBy", claimedBy);
            return tag;
        }

        private static AncientSectRecord load(CompoundNBT tag) {
            AncientSectRecord sect = new AncientSectRecord(tag.getString("Id"), tag.getString("Name"), tag.getString("Founder"),
                    tag.getString("FounderRealm"), tag.getString("Status"), tag.getString("Era"),
                    tag.getString("History"), tag.getString("LegacyName"), tag.getString("LostTechnique"),
                    tag.getString("Landmark"), tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"),
                    tag.getBoolean("Discovered"), tag.getBoolean("Generated"));
            sect.trialOwner = tag.getString("TrialOwner");
            sect.trialProgress = Math.max(0, Math.min(4, tag.getInt("TrialProgress")));
            sect.claimed = tag.getBoolean("Claimed");
            sect.started = tag.getBoolean("Started");
            sect.claimedBy = tag.getString("ClaimedBy");
            return sect;
        }
    }
}
