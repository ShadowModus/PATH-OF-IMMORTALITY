package ru.pathofimmortality.world;

import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.entity.AncientGuardianEntity;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.registry.ModBlocks;
import ru.pathofimmortality.registry.ModItems;

import java.util.UUID;

/**
 * Испытания древних наследий: индивидуальная последовательность рун,
 * победа над хранителем и однократное пробуждение реликвии предка.
 */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientInheritanceEvents {
    private AncientInheritanceEvents() { }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        ServerWorld world = (ServerWorld) event.getWorld();
        BlockPos clicked = event.getPos();
        // Испытания идут только в верхнем мире и только у рун и алтаря.
        if (world.getDimensionKey() != net.minecraft.world.World.OVERWORLD) return;
        net.minecraft.block.Block block = world.getBlockState(clicked).getBlock();
        if (block != ModBlocks.ANCIENT_RUNE_STONE.get() && block != ModBlocks.SPIRIT_ALTAR.get()) return;
        AncientSectWorldData data = AncientSectWorldData.get(world);

        for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
            BlockPos vault = sect.getPosition().add(0, -40, 0);
            int pillar = getPillarIndex(vault, clicked);
            if (pillar >= 0 && world.getBlockState(clicked).getBlock() == ModBlocks.ANCIENT_RUNE_STONE.get()) {
                activateRune(event, world, player, data, sect, pillar, clicked);
                return;
            }
            if (clicked.equals(vault) && world.getBlockState(clicked).getBlock() == ModBlocks.SPIRIT_ALTAR.get()) {
                awakenInheritance(event, world, player, data, sect, vault);
                return;
            }
        }
    }

    private static int getPillarIndex(BlockPos vault, BlockPos clicked) {
        BlockPos[] pillars = new BlockPos[]{
                vault.add(0, 4, -5), vault.add(5, 4, 0),
                vault.add(0, 4, 5), vault.add(-5, 4, 0)
        };
        for (int i = 0; i < pillars.length; i++) if (pillars[i].equals(clicked)) return i;
        return -1;
    }

    private static void activateRune(PlayerInteractEvent.RightClickBlock event, ServerWorld world,
                                     ServerPlayerEntity player, AncientSectWorldData data,
                                     AncientSectWorldData.AncientSectRecord sect, int pillar, BlockPos pos) {
        event.setCanceled(true);
        if (sect.isClaimed()) {
            player.sendStatusMessage(new StringTextComponent("§8Память этого предка уже обрела наследника."), true);
            return;
        }
        int progress = data.advanceInheritanceTrial(sect.id, player.getUniqueID(), pillar, sequenceFor(sect.id));
        if (progress == -2) {
            player.sendStatusMessage(new StringTextComponent("§8Печать больше не отвечает."), true);
            return;
        }
        if (progress < 0) {
            player.sendStatusMessage(new StringTextComponent("§cРуны погасли. Последовательность нарушена — начни снова по цветным меткам."), true);
            world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BASS, SoundCategory.BLOCKS, 0.8F, 0.7F);
            return;
        }
        world.spawnParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5D, pos.getY() + 0.7D,
                pos.getZ() + 0.5D, 18, 0.35D, 0.45D, 0.35D, 0.25D);
        world.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 0.8F, 1.1F);
        String memory = memoryFragment(sect.id, progress - 1);
        player.sendStatusMessage(new StringTextComponent("§5Фрагмент памяти предка: §f" + memory), false);
        if (progress >= 4) {
            player.sendStatusMessage(new StringTextComponent("§bЧетыре печати пробуждены. Победи хранителя святилища и вернись к алтарю предка."), true);
        } else {
            player.sendStatusMessage(new StringTextComponent("§dРуническая печать: " + progress + "/4. Следуй цветным следам."), true);
        }
    }

    private static void awakenInheritance(PlayerInteractEvent.RightClickBlock event, ServerWorld world,
                                           ServerPlayerEntity player, AncientSectWorldData data,
                                           AncientSectWorldData.AncientSectRecord sect, BlockPos altar) {
        event.setCanceled(true);
        if (sect.isClaimed()) {
            player.sendStatusMessage(new StringTextComponent("§8Наследие уже было передано достойному наследнику."), true);
            return;
        }
        if (data.getInheritanceTrialProgress(sect.id, player.getUniqueID()) < 4) {
            player.sendStatusMessage(new StringTextComponent("§7Алтарь безмолвен. Сначала пробуди четыре рунические печати."), true);
            return;
        }
        AxisAlignedBB guardianArea = new AxisAlignedBB(altar.add(-12, -3, -12), altar.add(13, 12, 13));
        boolean guardianAlive = !world.getEntitiesWithinAABB(AncientGuardianEntity.class, guardianArea,
                entity -> entity.isAlive()).isEmpty();
        if (guardianAlive) {
            player.sendStatusMessage(new StringTextComponent("§cХранитель ещё связан с этим наследием. Одолей его, прежде чем коснуться алтаря."), true);
            return;
        }
        if (!data.claimInheritance(sect.id, player.getUniqueID())) return;

        ItemStack relic = createRelic(sect.id);
        relic.getOrCreateTag().putString("AncientLegacy", sect.id);
        if (!player.inventory.addItemStackToInventory(relic)) {
            ItemEntity dropped = new ItemEntity(world, player.getPosX(), player.getPosY() + 0.5D, player.getPosZ(), relic);
            world.addEntity(dropped);
        }
        final String hiddenPath = hiddenPathFor(sect.id);
        final boolean[] pathUnlocked = new boolean[]{false};
        player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(cultivator -> {
            pathUnlocked[0] = cultivator.unlockHiddenPath(hiddenPath);
            cultivator.addDaoInsight(120);
            cultivator.addPathMastery(80);
            CultivationNetwork.sync(player, cultivator);
        });
        data.markDiscovered(sect.id);

        // Пробуждение наследия становится мировым событием: все находящиеся
        // в этом измерении игроки узнают, какая древняя секта обрела наследника.
        String worldAnnouncement = "§6[Небесное знамение] §e" + player.getName().getString()
                + " пробудил наследие древней организации: " + sect.name + "!";
        for (ServerPlayerEntity witness : world.getPlayers()) {
            witness.sendStatusMessage(new StringTextComponent(worldAnnouncement), false);
        }

        world.spawnParticle(ParticleTypes.PORTAL, altar.getX() + 0.5D, altar.getY() + 1.0D,
                altar.getZ() + 0.5D, 80, 1.4D, 1.2D, 1.4D, 0.6D);
        world.spawnParticle(ParticleTypes.END_ROD, altar.getX() + 0.5D, altar.getY() + 1.0D,
                altar.getZ() + 0.5D, 48, 0.8D, 1.0D, 0.8D, 0.04D);
        world.spawnParticle(ParticleTypes.ENCHANT, altar.getX() + 0.5D, altar.getY() + 1.0D,
                altar.getZ() + 0.5D, 64, 1.2D, 1.0D, 1.2D, 0.8D);
        world.playSound(null, altar, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.0F, 0.75F);
        String pathMessage = pathUnlocked[0]
                ? " §dОткрыт скрытый путь: " + ru.pathofimmortality.cultivation.CultivationPath.displayName(hiddenPath) + "."
                : "";
        player.sendStatusMessage(new StringTextComponent("§6Память предка пробудилась! Вы получили реликвию: " + relic.getDisplayName().getString()
                + ". §b+120 прозрения Дао, +80 мастерства пути." + pathMessage), false);
    }

    private static ItemStack createRelic(String id) {
        if ("jade_lotus".equals(id)) {
            ItemStack stack = new ItemStack(ModItems.JADE_SPIRIT_FAN.get());
            stack.setDisplayName(new StringTextComponent("Веер Возрождения Нефритового Лотоса"));
            return stack;
        }
        if ("heaven_thunder".equals(id)) {
            ItemStack stack = new ItemStack(ModItems.CELESTIAL_QI_STAFF.get());
            stack.setDisplayName(new StringTextComponent("Жезл Девяти Небесных Громов"));
            return stack;
        }
        if ("void_keepers".equals(id)) {
            ItemStack stack = new ItemStack(Items.NETHER_STAR);
            stack.setDisplayName(new StringTextComponent("Осколок Первого Разлома"));
            return stack;
        }
        ItemStack stack = new ItemStack(ModItems.AZURE_WIND_SWORD.get());
        stack.setDisplayName(new StringTextComponent("Наследие Лазурного Клинка"));
        return stack;
    }

    private static String memoryFragment(String id, int index) {
        String[][] memories = new String[][]{
                {
                        "Ли Цзяньсю поднял меч против небесной кары, чтобы ученики успели покинуть гору.",
                        "Последний удар рассёк не врага, а печать, скрывавшую архив.",
                        "Если клинок ищет славы, он ослепнет; если защищает других — найдёт Дао.",
                        "Когда рухнут четыре башни, пусть наследник восстановит не стены, а клятву."
                },
                {
                        "Шэнь Юэ посадила последний нефритовый росток в день, когда исчез дворец.",
                        "Корни лотоса помнят воду даже после высыхания озера.",
                        "Жизнь и увядание — два вдоха одного и того же Дао.",
                        "Не срывай цветок ради силы: дождись, пока он сам раскроет сердцевину."
                },
                {
                        "Громовой Истинный услышал предупреждение Небес, но не отступил.",
                        "Девять ударов закалили храм; десятый расколол его основание.",
                        "Молния не принадлежит тому, кто ловит её, — лишь тому, кто выдерживает её суд.",
                        "Пусть новый наследник укротит силу, которую мы приняли за власть."
                },
                {
                        "Безымянный Предок запечатал разлом собственным именем.",
                        "Пустота не уничтожает путь — она скрывает его от недостойных глаз.",
                        "Тот, кто ищет выход, должен сначала понять, что именно было заперто.",
                        "Когда печать ослабнет, не открывай врата прежде, чем узнаешь, кто стучит."
                }
        };
        int sectIndex = "jade_lotus".equals(id) ? 1 : "heaven_thunder".equals(id) ? 2
                : "void_keepers".equals(id) ? 3 : 0;
        return memories[sectIndex][Math.max(0, Math.min(3, index))];
    }

    private static String hiddenPathFor(String id) {
        if ("jade_lotus".equals(id)) return "life_death";
        if ("heaven_thunder".equals(id)) return "heavenly_thunder";
        if ("void_keepers".equals(id)) return "void";
        return "causality";
    }

    private static int[] sequenceFor(String id) {
        if ("jade_lotus".equals(id)) return new int[]{1, 0, 3, 2};
        if ("heaven_thunder".equals(id)) return new int[]{0, 1, 2, 3};
        if ("void_keepers".equals(id)) return new int[]{0, 2, 3, 1};
        return new int[]{0, 2, 1, 3};
    }
}
