package ru.pathofimmortality.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.IItemTier;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;

/** Оружие культиватора с отображением духовного ранга и требования к освоению. */
public class CultivationWeaponItem extends SwordItem {
    private final String weaponRank;
    private final String requiredRealm;
    private final String specialAbility;

    public CultivationWeaponItem(IItemTier tier, int attackDamage, float attackSpeed,
            Properties properties, String weaponRank, String requiredRealm, String specialAbility) {
        super(tier, attackDamage, attackSpeed, properties);
        this.weaponRank = weaponRank;
        this.requiredRealm = requiredRealm;
        this.specialAbility = specialAbility;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
            List<ITextComponent> tooltip, ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        tooltip.add(new StringTextComponent("§6Ранг оружия: §e" + weaponRank));
        tooltip.add(new StringTextComponent("§7Требуемое царство: " + requiredRealm));
        tooltip.add(new StringTextComponent("§bОсобая техника: " + specialAbility + " §7[R]"));
    }
}
