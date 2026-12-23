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
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.network.CultivationNetwork;

/** Пилюля последовательно восстанавливает до двух повреждённых меридианов. */
public class MeridianRecoveryPillItem extends Item {
    public MeridianRecoveryPillItem(Properties properties) { super(properties); }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (world.isClientSide) return ActionResult.success(stack);
        if (!(player instanceof ServerPlayerEntity)) return ActionResult.pass(stack);

        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        boolean repaired = serverPlayer.getCapability(CultivatorProvider.CAPABILITY).map(data -> {
            data.setMeditating(false);
            boolean changed = data.repairMeridian();
            if (changed) changed = data.repairMeridian() || changed;
            return changed;
        }).orElse(false);

        if (!repaired) {
            serverPlayer.displayClientMessage(new StringTextComponent("Нет повреждённых меридианов."), true);
            return ActionResult.fail(stack);
        }

        if (!serverPlayer.abilities.instabuild) stack.shrink(1);
        world.playSound(null, serverPlayer.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                SoundCategory.PLAYERS, 0.7F, 1.0F);
        serverPlayer.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data ->
                CultivationNetwork.sync(serverPlayer, data));
        serverPlayer.displayClientMessage(new StringTextComponent("Пилюля восстановила повреждённые меридианы."), true);
        return ActionResult.sidedSuccess(stack, false);
    }
}
