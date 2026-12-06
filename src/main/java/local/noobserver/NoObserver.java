package local.noobserver;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

public final class NoObserver implements ModInitializer {
 public static final Logger LOGGER=LoggerFactory.getLogger("noobserver");
 private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
 private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("noobserver.json");
 private static volatile Config config=new Config();
 private record Corner(String world, BlockPos pos) {}
 private static final Map<UUID,Corner> POS1=new HashMap<>(), POS2=new HashMap<>();

 public static final class Region {
  public String name,world;
  public int minX,minY,minZ,maxX,maxY,maxZ;
  public Region(String name,String world,int x1,int y1,int z1,int x2,int y2,int z2) {
   this.name=name;this.world=world;
   minX=Math.min(x1,x2);minY=Math.min(y1,y2);minZ=Math.min(z1,z2);
   maxX=Math.max(x1,x2);maxY=Math.max(y1,y2);maxZ=Math.max(z1,z2);
  }
  public boolean contains(String dimension,int x,int y,int z) {
   return world.equals(dimension)&&x>=minX&&x<=maxX&&y>=minY&&y<=maxY&&z>=minZ&&z<=maxZ;
  }
 }
 public static final class Config {
  public boolean enabled=true;
  public List<Region> regions=List.of();
 }
 public static boolean blocked(Object view,BlockPos pos) {
  Config snapshot=config;
  if(!snapshot.enabled||!(view instanceof World world)||world.isClient())return false;
  String dimension=world.getRegistryKey().getValue().toString();
  for(Region region:snapshot.regions)if(region.contains(dimension,pos.getX(),pos.getY(),pos.getZ()))return true;
  return false;
 }
 private static int integer(JsonObject o,String name) {
  JsonElement e=o.get(name);
  if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException("Invalid integer: "+name);
  return e.getAsBigDecimal().intValueExact();
 }
 private static String string(JsonObject o,String name) {
  JsonElement e=o.get(name);
  if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isString()||e.getAsString().isBlank())throw new IllegalArgumentException("Invalid string: "+name);
  return e.getAsString();
 }
 static Config parse(String json) {
  JsonObject o=JsonParser.parseString(json).getAsJsonObject();
  Config next=new Config();
  JsonElement enabled=o.get("enabled");
  if(enabled!=null&&enabled.isJsonPrimitive()&&enabled.getAsJsonPrimitive().isBoolean())next.enabled=enabled.getAsBoolean();
  Map<String,Region> regions=new LinkedHashMap<>();
  if(o.has("regions")&&o.get("regions").isJsonArray())for(JsonElement e:o.getAsJsonArray("regions")) {
   try {
    JsonObject r=e.getAsJsonObject();String name=string(r,"name"),world=string(r,"world");
    if(!world.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("Invalid world identifier");
    regions.put(name,new Region(name,world,integer(r,"minX"),integer(r,"minY"),integer(r,"minZ"),integer(r,"maxX"),integer(r,"maxY"),integer(r,"maxZ")));
   }catch(RuntimeException ex){LOGGER.warn("Skipping invalid noobserver region: {} ({})",e,ex.getMessage());}
  }
  next.regions=List.copyOf(regions.values());return next;
 }
 private static synchronized boolean load() {
  try {
   if(Files.exists(FILE))config=parse(Files.readString(FILE));
   else {Config defaults=new Config();save(defaults);config=defaults;}
   return true;
  }catch(Exception ex){LOGGER.error("Cannot read noobserver.json; keeping current configuration (defaults on first startup)",ex);return false;}
 }
 private static void save(Config next)throws IOException {
  Files.createDirectories(FILE.getParent());
  Path tmp=FILE.resolveSibling("noobserver.json.tmp");Files.writeString(tmp,GSON.toJson(next)+System.lineSeparator());
  try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
  catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
 }
 private static int reply(ServerCommandSource s,String msg){s.sendFeedback(()->Text.literal(msg),false);return 1;}
 private static int error(ServerCommandSource s,String msg){s.sendError(Text.literal(msg));return 0;}
 private static synchronized int commit(ServerCommandSource s,Config next,String action) {
  try{save(next);config=next;LOGGER.info("{} by {}; enabled={}, regions={}",action,s.getName(),next.enabled,next.regions.size());return reply(s,action);}
  catch(IOException ex){LOGGER.error("Cannot save noobserver.json",ex);return error(s,"Save failed; no changes applied.");}
 }
 private static void broadcast(ServerCommandSource s,Region region,String action) {
  s.getServer().getPlayerManager().broadcast(Text.literal("[禁用侦测器] 已"+action+"区域 "+region.name+"（"+region.world+"）：X "+region.minX+"~"+region.maxX+", Y "+region.minY+"~"+region.maxY+", Z "+region.minZ+"~"+region.maxZ),false);
 }
 private static int select(ServerCommandSource s,boolean first)throws com.mojang.brigadier.exceptions.CommandSyntaxException {
  ServerPlayerEntity player=s.getPlayerOrThrow();
  Corner corner=new Corner(s.getWorld().getRegistryKey().getValue().toString(),BlockPos.ofFloored(player.getX(),player.getY(),player.getZ()));
  (first?POS1:POS2).put(player.getUuid(),corner);
  return reply(s,(first?"pos1":"pos2")+" = "+corner.world+" "+corner.pos.toShortString());
 }
 private static int add(ServerCommandSource s,String name)throws com.mojang.brigadier.exceptions.CommandSyntaxException {
  ServerPlayerEntity player=s.getPlayerOrThrow();UUID id=player.getUuid();Corner a=POS1.get(id),b=POS2.get(id);
  if(a==null||b==null)return error(s,"Select both corners using /noobserver pos1 and pos2 first.");
  String world=s.getWorld().getRegistryKey().getValue().toString();
  if(!a.world.equals(world)||!b.world.equals(world))return error(s,"Both selections must be in your current dimension; select again.");
  Region region=new Region(name,world,a.pos.getX(),a.pos.getY(),a.pos.getZ(),b.pos.getX(),b.pos.getY(),b.pos.getZ());
  Config next=new Config();next.enabled=config.enabled;List<Region> regions=new ArrayList<>(config.regions);
  boolean replaced=regions.removeIf(r->r.name.equals(name));regions.add(region);next.regions=List.copyOf(regions);
  int result=commit(s,next,(replaced?"Updated":"Added")+" region "+GSON.toJson(region));
  if(result==1)broadcast(s,region,replaced?"更新":"添加");return result;
 }
 private static int remove(ServerCommandSource s,String name) {
  Config next=new Config();next.enabled=config.enabled;List<Region> regions=new ArrayList<>(config.regions);
  Region region=regions.stream().filter(r->r.name.equals(name)).findFirst().orElse(null);
  if(!regions.removeIf(r->r.name.equals(name)))return error(s,"Unknown region: "+name);
  next.regions=List.copyOf(regions);int result=commit(s,next,"Removed region "+name);
  if(result==1)broadcast(s,region,"移除");return result;
 }
 private static int toggle(ServerCommandSource s,boolean enabled) {
  Config next=new Config();next.enabled=enabled;next.regions=config.regions;return commit(s,next,"No Observer "+(enabled?"on":"off"));
 }
 @Override public void onInitialize() {
  load();LOGGER.info("No Observer MOD loaded; enabled={}, regions={}",config.enabled,config.regions.size());
  CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(literal("noobserver")
   .requires(s->s.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
   .executes(c->reply(c.getSource(),GSON.toJson(config)))
   .then(literal("pos1").executes(c->select(c.getSource(),true)))
   .then(literal("pos2").executes(c->select(c.getSource(),false)))
   .then(literal("add").then(argument("name",StringArgumentType.word()).executes(c->add(c.getSource(),StringArgumentType.getString(c,"name")))))
   .then(literal("remove").then(argument("name",StringArgumentType.word()).executes(c->remove(c.getSource(),StringArgumentType.getString(c,"name")))))
   .then(literal("list").executes(c->reply(c.getSource(),GSON.toJson(config.regions))))
   .then(literal("reload").executes(c->{boolean ok=load();LOGGER.info("Reload by {}; success={}, enabled={}, regions={}",c.getSource().getName(),ok,config.enabled,config.regions.size());return ok?reply(c.getSource(),"Reloaded; enabled="+config.enabled+", regions="+config.regions.size()):error(c.getSource(),"Reload failed; keeping current config. Check server log.");}))
   .then(literal("on").executes(c->toggle(c.getSource(),true)))
   .then(literal("off").executes(c->toggle(c.getSource(),false)))
  ));
 }
}
