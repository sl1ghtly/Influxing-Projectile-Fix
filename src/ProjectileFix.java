package xyz.influxing.projectilefix;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import org.bukkit.command.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.SculkShrieker;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.world.GenericGameEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.CraftWorld;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import java.lang.reflect.Method;

public final class ProjectileFix extends JavaPlugin implements Listener {
    private record Signal(UUID arrow, Location location) {}
    private final ThreadLocal<Signal> signal = new ThreadLocal<>();
    private Method occluded;
    private Method trackerMethod;
    private static final String TARGET = "universal";
    private java.util.Optional<net.minecraft.world.entity.monster.warden.WardenSpawnTracker> tracker(Player player) {
        try {
            Object result = trackerMethod.invoke(((CraftPlayer)player).getHandle());
            if (result instanceof java.util.Optional<?> opt) result = opt.orElse(null);
            return java.util.Optional.ofNullable((net.minecraft.world.entity.monster.warden.WardenSpawnTracker) result);
        } catch (ReflectiveOperationException ex) { throw new IllegalStateException("Warden tracker access failed", ex); }
    }
    private final ConcurrentHashMap<String, LongAdder> counts = new ConcurrentHashMap<>();
    private void count(String key) { counts.computeIfAbsent(key,k->new LongAdder()).increment(); }
    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if(args.length!=2 || !args[0].equalsIgnoreCase("status")) { sender.sendMessage("Usage: /projectilefix status <player>"); return true; }
        Player p=Bukkit.getPlayerExact(args[1]);
        sender.sendMessage("Projectile Fix counters: "+new java.util.TreeMap<>(counts));
        if(p==null) { sender.sendMessage("Player not online"); return true; }
        p.getScheduler().run(this,task->{ var t=tracker(p);
            String result=t.map(x->"Warning="+x.getWarningLevel()+" cooldown="+x.cooldownTicks+" sinceWarning="+x.ticksSinceLastWarning).orElse("No tracker");
            getLogger().info(p.getName()+": "+result);
            if(sender instanceof Player sp) sp.getScheduler().run(this,a->sp.sendMessage(result),null); else sender.sendMessage(result);
        },null); return true;
    }
    @Override public void onEnable() {
        String version = Bukkit.getMinecraftVersion();
        if (!(TARGET.equals("universal") ? java.util.Set.of("1.21.11", "26.1.2", "26.2", "26.3").contains(version) : TARGET.equals(version))) {
            getLogger().severe("Unsupported Minecraft version " + version + " for " + TARGET + " build");
            getServer().getPluginManager().disablePlugin(this); return;
        }
        saveDefaultConfig();
        try { trackerMethod = net.minecraft.server.level.ServerPlayer.class.getMethod("getWardenSpawnTracker"); occluded = VibrationSystem.Listener.class.getDeclaredMethod("isOccluded", Level.class, Vec3.class, Vec3.class); occluded.setAccessible(true); }
        catch (ReflectiveOperationException e) { getLogger().severe("Unsupported server build: " + e); getServer().getPluginManager().disablePlugin(this); return; }
        getServer().getPluginManager().registerEvents(this,this);
        getLogger().info("Projectile Fix enabled (experimental remote shrieker cooldown bridge).");
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void signal(GenericGameEvent e) {
        signal.remove();
        if(e.getEvent()==GameEvent.SCULK_SENSOR_TENDRILS_CLICKING) count("sensor-click-"+(e.getEntity()==null?"null":e.getEntity().getType().name()));
        if(e.getEvent()==GameEvent.SCULK_SENSOR_TENDRILS_CLICKING && e.getEntity() instanceof AbstractArrow a)
            signal.set(new Signal(a.getUniqueId(),e.getLocation().clone().add(.5,.5,.5)));
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void receive(BlockReceiveGameEvent e) {
        if(e.getEvent()!=GameEvent.SCULK_SENSOR_TENDRILS_CLICKING) return;
        if(!(e.getBlock().getBlockData() instanceof SculkShrieker)) return;
        count("shrieker-click-"+(e.getEntity()==null?"null":e.getEntity().getType().name()));
        if(!e.isCancelled() || !(e.getEntity() instanceof AbstractArrow arrow)) return;
        count("remote-candidate");
        Block b=e.getBlock();
        if(!Bukkit.isOwnedByCurrentRegion(b.getLocation()) || !Bukkit.isOwnedByCurrentRegion(arrow)) return;
        if(!(b.getBlockData() instanceof SculkShrieker s) || !s.isCanSummon() || s.isShrieking()) return;
        Signal sig=signal.get();
        if(sig==null || !sig.arrow().equals(arrow.getUniqueId()) || !sig.location().getWorld().equals(b.getWorld())) return;
        Location center=b.getLocation().add(.5,.5,.5);
        if(sig.location().distanceSquared(center)>64 || !Bukkit.isOwnedByCurrentRegion(center,2)) { count("region-or-distance-rejected"); return; }
        if(b.getWorld().getDifficulty()==Difficulty.PEACEFUL || !Boolean.TRUE.equals(b.getWorld().getGameRuleValue(GameRules.SPAWN_WARDENS))) return;
        Projectile p=(Projectile)((CraftEntity)arrow).getHandle();
        if(p.owner==null || p.getOwner()!=null) { count("owner-missing-or-local"); return; }
        UUID owner=p.owner.getUUID();
        Player player=Bukkit.getPlayer(owner);
        if(player==null) { count("owner-offline"); return; }
        count("remote-owner-found");
        try { Location l=sig.location(); if((boolean)occluded.invoke(null,((CraftWorld)b.getWorld()).getHandle(),new Vec3(l.getX(),l.getY(),l.getZ()),new Vec3(center.getX(),center.getY(),center.getZ()))) { count("occluded"); return; } }
        catch(ReflectiveOperationException ex) { getLogger().warning("Occlusion check failed: "+ex); return; }
        if(!b.getWorld().getNearbyEntities(center,24,24,24,x->x instanceof Warden).isEmpty()) { count("nearby-warden"); return; }
        count("scheduled");
        World world=b.getWorld();
        player.getScheduler().runDelayed(this,task->{
            if(!player.isOnline() || !player.getWorld().equals(world) || player.getGameMode()==GameMode.SPECTATOR || player.isDead()) return;
            var tracker=tracker(player);
            tracker.ifPresent(t->{ if(t.cooldownTicks==0) { t.cooldownTicks=200; count("cooldown-applied"); if(getConfig().getBoolean("cosmetic-feedback",true)) feedback(center, t.getWarningLevel()); if(getConfig().getBoolean("debug",false)) getLogger().info("Remote cooldown applied to "+owner); }});
        },null,Math.max(1,(long)Math.floor(sig.location().distance(center))));
    }
    // Cosmetic only: never change block state or invoke vanilla warning/spawn logic.
    private void feedback(Location center, int warning) {
        Bukkit.getRegionScheduler().run(this, center, task -> {
            World world = center.getWorld();
            if (!world.isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4)) return;
            if (!(center.getBlock().getBlockData() instanceof SculkShrieker s) || !s.isCanSummon() || s.isShrieking()) return;
            if (!s.isWaterlogged()) world.playSound(center, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.BLOCKS, 1f, 1f);
            world.spawnParticle(Particle.SHRIEK, center.clone().add(0,.5,0), 1, 0);
            count("cosmetic-feedback");
            Bukkit.getRegionScheduler().runDelayed(this, center, delayed -> {
            if (!world.isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4)) return;
            if (!(center.getBlock().getBlockData() instanceof SculkShrieker current) || !current.isCanSummon()) return;
            for (Player listener : Bukkit.getOnlinePlayers()) {
                listener.getScheduler().run(this, soundTask -> {
                    if (!listener.isOnline() || !listener.getWorld().equals(world)) return;
                    if (listener.getLocation().distanceSquared(center) > 1024.0) return;
                    listener.playSound(center, Sound.ENTITY_WARDEN_AGITATED, SoundCategory.MASTER, 8f, 0.5f);
                    listener.playSound(center, Sound.ENTITY_WARDEN_LISTENING_ANGRY, SoundCategory.MASTER, 8f, 0.5f);
                }, null);
            }
            }, 90L);
        });
    }

}
