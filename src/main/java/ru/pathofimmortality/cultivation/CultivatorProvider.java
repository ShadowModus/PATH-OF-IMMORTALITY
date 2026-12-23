package ru.pathofimmortality.cultivation;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
public class CultivatorProvider implements ICapabilitySerializable<CompoundNBT> {
    @CapabilityInject(CultivatorData.class) public static Capability<CultivatorData> CAPABILITY = null;
    private final CultivatorData data = new CultivatorData();
    private final LazyOptional<CultivatorData> optional = LazyOptional.of(() -> data);
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) { return cap == CAPABILITY ? optional.cast() : LazyOptional.empty(); }
    public void invalidate() { optional.invalidate(); }
    @Override public CompoundNBT serializeNBT() { return data.serializeNBT(); }
    @Override public void deserializeNBT(CompoundNBT nbt) { data.deserializeNBT(nbt); }
}
