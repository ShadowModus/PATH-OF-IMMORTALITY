package ru.pathofimmortality.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.world.World;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.network.CultivationNetwork;

/** Расходуемый предмет, восстанавливающий Ци на сервере. */
public class QiConsumableItem extends Item {
    private final int qiAmount;
    public QiConsumableItem(Properties properties, int qiAmount) { super(properties); this.qiAmount = qiAmount; }
    @Override public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!world.isClientSide) {
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                int before = data.getQi();
                data.addQi(qiAmount);
                if (data.getQi() > before) {
                    if (!player.abilities.instabuild) stack.shrink(1);
                    world.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.65F, 1.15F);
                    CultivationNetwork.sync((net.minecraft.entity.player.ServerPlayerEntity) player, data);
                }
            });
        }
        return ActionResult.sidedSuccess(stack, world.isClientSide);
    }
}
