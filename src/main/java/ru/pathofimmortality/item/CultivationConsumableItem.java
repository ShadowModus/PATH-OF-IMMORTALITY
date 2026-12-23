package ru.pathofimmortality.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import ru.pathofimmortality.cultivation.CultivatorData;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.network.CultivationNetwork;

/** Базовый предмет, который изменяет прогресс культиватора только на сервере. */
public class CultivationConsumableItem extends Item {
    public enum Effect { QI, REPAIR_MERIDIAN }
    private final Effect effect;
    private final int amount;

    public CultivationConsumableItem(Properties properties, Effect effect, int amount) {
        super(properties);
        this.effect = effect;
        this.amount = amount;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) return ActionResult.resultSuccess(stack);
        if (!(player instanceof ServerPlayerEntity)) return ActionResult.resultPass(stack);

        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        boolean applied = serverPlayer.getCapability(CultivatorProvider.CAPABILITY).map(data -> {
            data.setMeditating(false);
            if (effect == Effect.QI) {
                int before = data.getQi();
                data.addQi(amount);
                return data.getQi() > before;
            }
            return data.repairMeridian();
        }).orElse(false);

        if (!applied) {
            serverPlayer.sendStatusMessage(new StringTextComponent(
                    effect == Effect.QI ? "Запас Ци уже полон." : "Нет повреждённых меридианов."), true);
            return ActionResult.resultFail(stack);
        }

        if (!serverPlayer.abilities.isCreativeMode) stack.shrink(1);
        world.playSound(null, serverPlayer.getPosition(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.PLAYERS, 0.7F, 0.8F + world.rand.nextFloat() * 0.4F);
        serverPlayer.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> CultivationNetwork.sync(serverPlayer, data));
        serverPlayer.sendStatusMessage(new StringTextComponent(
                effect == Effect.QI ? "Вы поглотили духовную энергию." : "Меридиан восстановлен."), true);
        return ActionResult.resultSuccess(stack);
    }
}
