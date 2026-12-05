package local.noobserver.mixin;
import local.noobserver.NoObserver;
import net.minecraft.block.*;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.*;
import net.minecraft.world.tick.ScheduledTickView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(ObserverBlock.class)
public abstract class ObserverBlockMixin {
 @Inject(method="getStateForNeighborUpdate",at=@At("HEAD"),cancellable=true)
 private void neighbor(BlockState s,WorldView w,ScheduledTickView t,BlockPos p,Direction d,BlockPos np,BlockState ns,Random r,CallbackInfoReturnable<BlockState> c){if(NoObserver.blocked(w,p))c.setReturnValue(s);}
 @Inject(method="scheduledTick",at=@At("HEAD"),cancellable=true)
 private void tick(BlockState s,ServerWorld w,BlockPos p,Random r,CallbackInfo c){if(NoObserver.blocked(w,p))c.cancel();}
 @Inject(method="onBlockAdded",at=@At("HEAD"),cancellable=true)
 private void added(BlockState s,World w,BlockPos p,BlockState old,boolean notify,CallbackInfo c){if(NoObserver.blocked(w,p))c.cancel();}
 @Inject(method="getPlacementState",at=@At("RETURN"),cancellable=true)
 private void place(ItemPlacementContext ctx,CallbackInfoReturnable<BlockState> c){if(NoObserver.blocked(ctx.getWorld(),ctx.getBlockPos())&&c.getReturnValue()!=null)c.setReturnValue(c.getReturnValue().with(ObserverBlock.POWERED,false));}
 @Inject(method="getWeakRedstonePower",at=@At("HEAD"),cancellable=true)
 private void weak(BlockState s,BlockView w,BlockPos p,Direction d,CallbackInfoReturnable<Integer> c){if(NoObserver.blocked(w,p))c.setReturnValue(0);}
 @Inject(method="getStrongRedstonePower",at=@At("HEAD"),cancellable=true)
 private void strong(BlockState s,BlockView w,BlockPos p,Direction d,CallbackInfoReturnable<Integer> c){if(NoObserver.blocked(w,p))c.setReturnValue(0);}
}
