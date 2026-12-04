package zonezero.advancements;

import com.mojang.logging.LogUtils;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.stats.Stats;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Mod("zonezero_advancements")
public final class ZoneZeroAdvancements {
    private static final String MOD="zonezero_advancements";
    private static final String PERSISTED="PlayerPersisted";
    private static final String DATA=MOD+"_progress_v1";
    // Optional Tough As Nails key verified in the actual 1.21.1-10.1.0.13 jar.
    // Creating the key does not look it up or require that optional mod.
    private static final ResourceKey<DamageType> THIRST=ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("toughasnails","thirst"));
    private static final TagKey<EntityType<?>> ZOMBIES=TagKey.create(Registries.ENTITY_TYPE,id("zombies"));
    private static final TagKey<Item> ALCOHOL=TagKey.create(Registries.ITEM,id("alcohol"));
    private static final TagKey<Item> MEDICAL=TagKey.create(Registries.ITEM,id("medical_use"));
    private static final TagKey<Item> MELEE=TagKey.create(Registries.ITEM,id("melee_weapons"));
    private static final Map<UUID,double[]> LAST_POSITION=new HashMap<>();
    private static final Set<String> GUAI=Set.of("guaiguai:green_guaiguai","guaiguai:yellow_guaiguai","guaiguai:red_guaiguai","guaiguai:blue_guaiguai","guaiguai:purple_guaiguai","guaiguai:black_guaiguai");
    private static final String CAP="kubejs:bottle_cap", BOX="kubejs:bottle_cap_box";
    private static final Map<String,int[]> EXTERNAL=Map.ofEntries(
        Map.entry("revived",new int[]{1}),Map.entry("revive_other",new int[]{1,100,500}),
        Map.entry("downed_death",new int[]{1}),Map.entry("gun_headshot_kill",new int[]{1}),
        Map.entry("shelter_create",new int[]{1}),Map.entry("shelter_teleport",new int[]{1,10}),
        Map.entry("low_health_teleport",new int[]{1}),Map.entry("herb_thrombosis",new int[]{1}),
        Map.entry("medical_use",new int[]{1000}));
    private static final Map<UUID,ArrayDeque<Long>> ZOMBIE_BURSTS=new HashMap<>();
    private static final Map<UUID,ArrayDeque<Long>> FAKER_BURSTS=new HashMap<>();
    private static final Map<UUID,long[]> TRIPLE_MODES=new HashMap<>();
    private static final Map<UUID,Set<Item>> CRAFTED_ITEMS=new HashMap<>();
    private static final List<String> TRIBUTE_BOSSES=List.of("undead_revamp2:thehorrors","zombie_extreme:zero_patient");
    // Only the exact display of a synchronously backfilled award is muted.
    private static final ThreadLocal<Boolean> BACKFILL=new ThreadLocal<>();
    private static final ThreadLocal<DisplayInfo> SILENT_DISPLAY=new ThreadLocal<>();
    private static final Map<UUID,Long> SESSIONS=new HashMap<>();
    private static final Map<UUID,ArrayDeque<Long>> PHANTOM_BURSTS=new HashMap<>();
    private static final Map<UUID,ZoneRules.ActiveSession> ACTIVE_SESSIONS=new HashMap<>();
    private static final String THREE_TWELVE_URL="https://youtu.be/LYFciXBcXIQ?si=1a0qGr5T4eZBCfVY";
    private static final String LAST_LOGOUT="last_logout_ms";
    private static long afkMillis=ZoneRules.DEFAULT_AFK_MILLIS;
    private static final Map<UUID,Pair> LAST_KILLS=new HashMap<>(), LAST_DEATHS=new HashMap<>();
    private record Pair(UUID other,long tick) {}
    private static int boxValue=50;
    public ZoneZeroAdvancements() {
        loadConfiguration();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onPlace);
        NeoForge.EVENT_BUS.addListener(this::onFinishUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onLogin);
        NeoForge.EVENT_BUS.addListener(this::onClone);
        NeoForge.EVENT_BUS.addListener(this::onCrafted);
        NeoForge.EVENT_BUS.addListener(this::onLogout);
        NeoForge.EVENT_BUS.addListener(this::onTick);
        GunKillBridge.register();
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
    }
    private void onServerStarted(ServerStartedEvent event) {
        // CI boots without a connected player; proactively load the game-mode class for mixin validation.
        if (Boolean.getBoolean("zonezero.verifyConcreteHook"))
            LogUtils.getLogger().info("ZoneZero test: loaded {}",net.minecraft.server.level.ServerPlayerGameMode.class.getName());
        var manager=event.getServer().getAdvancements();
        long count=manager.getAllAdvancements().stream().filter(a->MOD.equals(a.id().getNamespace())).count();
        LogUtils.getLogger().info("ZoneZero: loaded {} advancement definitions (including root).",count);
        if (manager.get(id("root"))==null)
            LogUtils.getLogger().warn("ZoneZero: root advancement is missing; inspect data pack loading.");
        if (Boolean.getBoolean("zonezero.verifyCompactLayout"))
            CompactAdvancementLayout.verify(manager.getAllAdvancements());
        if (Boolean.getBoolean("zonezero.verifyChatAnnouncements"))
            verifyChatAnnouncements(event.getServer());
        if (Boolean.getBoolean("zonezero.verifyDeprivationDeathTypes"))
            verifyDeprivationDeathTypes(event.getServer());
    }
    /** Exact final damage source. The optional mod's resource key needs no class linkage. */
    private static String deprivationDeath(DamageSource source) {
        if (source.is(DamageTypes.STARVE)) return "starvation_death";
        if (source.is(THIRST)) return "thirst_death";
        return null;
    }
    /** Isolated CI uses a test-only datapack emulating the verified optional damage keys. */
    private static void verifyDeprivationDeathTypes(net.minecraft.server.MinecraftServer server) {
        var sources=server.overworld().damageSources();
        var hyperthermia=ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("toughasnails","hyperthermia"));
        var registry=server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        if (!"starvation_death".equals(deprivationDeath(sources.starve()))
                || !"thirst_death".equals(deprivationDeath(new DamageSource(registry.getHolderOrThrow(THIRST))))
                || deprivationDeath(sources.drown())!=null
                || deprivationDeath(new DamageSource(registry.getHolderOrThrow(hyperthermia)))!=null
                || deprivationDeath(sources.generic())!=null)
            throw new IllegalStateException("Incorrect starvation/thirst cause discrimination");
        LogUtils.getLogger().info("ZoneZero test: verified exact starvation and Tough As Nails thirst damage types.");
    }
    /** Called by the vanilla announcement formatter, not a second event broadcast. */
    public static boolean isOwnAnnouncement(AdvancementHolder holder) {
        return MOD.equals(holder.id().getNamespace()) && !holder.id().getPath().equals("root");
    }
    public static boolean isSilentDisplay(DisplayInfo display) {
        return display!=null && display==SILENT_DISPLAY.get();
    }
    /** Vanilla-style green bracketed title; white description, one naturally wrapped entry. */
    public static MutableComponent formatAnnouncement(Component playerName, DisplayInfo display) {
        String description=display.getDescription().getString().replace("\r","").replace("\n"," ");
        MutableComponent detail=Component.literal("。"+description).withStyle(ChatFormatting.WHITE);
        // Keep the old announcement structure; only this one explicit link
        // receives OPEN_URL styling. The advancement screen keeps literal text.
        if (display.getTitle().getString().equals("3時12分")) {
            int link=description.indexOf(THREE_TWELVE_URL);
            if (link>=0) {
                detail=Component.literal("。"+description.substring(0,link)).withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(THREE_TWELVE_URL).withStyle(style->style
                        .withColor(ChatFormatting.WHITE).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL,THREE_TWELVE_URL))))
                    .append(Component.literal(description.substring(link+THREE_TWELVE_URL.length())).withStyle(ChatFormatting.WHITE));
            }
        }
        return Component.empty().append(playerName)
            .append(Component.literal(" 已完成進度 ").withStyle(ChatFormatting.WHITE))
            .append(Component.literal("["+display.getTitle().getString()+"]").withStyle(ChatFormatting.GREEN))
            .append(detail);
    }
    /** Strictly opt-in isolated CI: exercise vanilla formatter and bridge-visible flag. */
    private static void verifyChatAnnouncements(net.minecraft.server.MinecraftServer server) {
        var fake=net.neoforged.neoforge.common.util.FakePlayerFactory.get(server.overworld(),
            new com.mojang.authlib.GameProfile(UUID.fromString("a62ab996-8b00-4a7c-9e15-2bf775862161"),"ZZ_Chat_Test"));
        var manager=server.getAdvancements();
        var ordinary=Objects.requireNonNull(manager.get(id("death/1")));
        var hidden=Objects.requireNonNull(manager.get(id("hidden/barehand_concrete_break/1")));
        var preview=ordinary.value().display().orElseThrow().getType().createAnnouncement(ordinary,fake);
        var segments=preview.getSiblings();
        if (segments.size()!=4
                || !segments.get(1).getString().equals(" 已完成進度 ")
                || !segments.get(2).getString().equals("[初見殺]")
                || !segments.get(3).getString().startsWith("。"))
            throw new IllegalStateException("Unexpected achievement chat component structure");
        if (segments.get(1).getStyle().getColor().getValue()!=0xffffff
                || segments.get(2).getStyle().getColor().getValue()!=0x55ff55
                || segments.get(3).getStyle().getColor().getValue()!=0xffffff)
            throw new IllegalStateException("Achievement chat prefix/title/description colors differ from white/green/white");
        LogUtils.getLogger().info("ZoneZero test: verified white prefix, green bracketed title, white description.");
        var time=Objects.requireNonNull(manager.get(id("hidden/three_twelve/1")));
        var timeDisplay=time.value().display().orElseThrow();
        var timeAnnouncement=timeDisplay.getType().createAnnouncement(time,fake);
        var timeDetail=timeAnnouncement.getSiblings().get(3);
        if (timeDisplay.getDescription().getString().contains("\n")
                || !timeDetail.getString().contains(THREE_TWELVE_URL)
                || timeDetail.getSiblings().stream().noneMatch(c->
                    c.getString().equals(THREE_TWELVE_URL) && c.getStyle().getClickEvent()!=null
                    && c.getStyle().getClickEvent().getAction()==ClickEvent.Action.OPEN_URL
                    && c.getStyle().getClickEvent().getValue().equals(THREE_TWELVE_URL)))
            throw new IllegalStateException("3:12 description must omit the condition and retain the clickable URL");
        LogUtils.getLogger().info("ZoneZero test: verified secret 3:12 description and clickable URL.");
        var root=Objects.requireNonNull(manager.get(id("root")));
        var unrelated=Objects.requireNonNull(manager.get(ResourceLocation.fromNamespaceAndPath("minecraft","story/root")));
        DisplayInfo ordinaryDisplay=ordinary.value().display().orElseThrow();
        DisplayInfo hiddenDisplay=hidden.value().display().orElseThrow();
        DisplayInfo otherDisplay=unrelated.value().display().orElseThrow();
        boolean otherFlag=otherDisplay.shouldAnnounceChat();
        if (!ordinaryDisplay.shouldAnnounceChat() || !hiddenDisplay.shouldAnnounceChat()
                || root.value().display().orElseThrow().shouldAnnounceChat())
            throw new IllegalStateException("Incorrect advancement announcement eligibility");
        SILENT_DISPLAY.set(ordinaryDisplay);
        try {
            if (ordinaryDisplay.shouldAnnounceChat() || !hiddenDisplay.shouldAnnounceChat()
                    || otherDisplay.shouldAnnounceChat()!=otherFlag)
                throw new IllegalStateException("Historical award muting must affect only its own display");
        } finally { SILENT_DISPLAY.remove(); }
        if (!ordinaryDisplay.shouldAnnounceChat())
            throw new IllegalStateException("Historical award muting leaked");
        if (otherDisplay.getType().createAnnouncement(unrelated,fake).getString().contains(" 已完成進度 "))
            throw new IllegalStateException("Unrelated advancement was reformatted");
        server.getPlayerList().broadcastSystemMessage(preview,false);
        server.getPlayerList().broadcastSystemMessage(hiddenDisplay.getType().createAnnouncement(hidden,fake),false);
        LogUtils.getLogger().info("ZoneZero test: verified vanilla announcement formatting, bridge eligibility and scoped silent backfill.");
    }
    private static ResourceLocation id(String path) {return ResourceLocation.fromNamespaceAndPath(MOD,path);}
    private static void loadConfiguration() {
        Path path=FMLPaths.CONFIGDIR.get().resolve("zonezero_advancements.properties");
        Properties p=new Properties();
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) Files.writeString(path,"# Zone Zero economy: 1 box = 50 bottle caps. 0 disables box conversion.\nbottleCapBoxValue=50\n# Minutes without a server-recognized player action count as AFK for achievements. Does not kick players.\nactiveAfkTimeoutMinutes=5\n");
            try (var in=Files.newInputStream(path)) {p.load(in);}
            boxValue=Math.max(0,Integer.parseInt(p.getProperty("bottleCapBoxValue","50")));
            try {
                int minutes=Integer.parseInt(p.getProperty("activeAfkTimeoutMinutes","5").trim());
                if (minutes<1 || minutes>60) throw new NumberFormatException("AFK timeout must be 1-60 minutes");
                afkMillis=minutes*60_000L;
            } catch (NumberFormatException e) {
                afkMillis=ZoneRules.DEFAULT_AFK_MILLIS;
                LogUtils.getLogger().warn("ZoneZero: invalid activeAfkTimeoutMinutes; using 5 minutes.");
            }
        } catch (IOException|NumberFormatException e) {
            boxValue=0;
            LogUtils.getLogger().warn("ZoneZero: invalid achievement configuration; bottle cap boxes ignored.",e);
        }
    }
    private static CompoundTag data(ServerPlayer p) {
        var root=p.getPersistentData();
        if (!root.contains(PERSISTED)) root.put(PERSISTED,new CompoundTag());
        var persisted=root.getCompound(PERSISTED);
        if (!persisted.contains(DATA)) persisted.put(DATA,new CompoundTag());
        return persisted.getCompound(DATA);
    }
    private static int add(ServerPlayer p,String key) {
        var d=data(p);
        int previous=d.getInt(key);
        int result=previous==Integer.MAX_VALUE?previous:previous+1;
        d.putInt(key,result);
        return result;
    }
    private static void record(ServerPlayer p,String event,int...thresholds) {
        int count=add(p,"hidden_"+event);
        for(int n:thresholds) if(count>=n) award(p,"hidden/"+event+"/"+n);
    }
    /** Server-side integration point: invoke only after a confirmed successful mod event.
     * No packet, client API or command is provided; external events cannot spoof counters remotely.
     */
    public static boolean recordExternal(ServerPlayer player,String event) {
        int[] thresholds=EXTERNAL.get(event);
        if (player==null || thresholds==null || player.getServer()==null || !player.getServer().isSameThread()) return false;
        record(player,event,thresholds);
        if (event.equals("gun_headshot_kill") && data(player).getInt("hidden_gun_headshot_kill")>=50)
            award(player,"hidden/headshot_master/1");
        if (event.equals("revive_other") && add(player,"rescue_streak")>=10)
            award(player,"hidden/no_one_left_behind/1");
        return true;
    }
    private void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        SESSIONS.put(p.getUUID(),System.nanoTime());
        checkThreeTwelve(p);
        if (realPlayer(p)) {
            if (!done(p,"hidden/active_eight_hours/1"))
                ACTIVE_SESSIONS.put(p.getUUID(),new ZoneRules.ActiveSession(Util.getMillis()));
            // Consume an actual preceding logout timestamp; first install and unknown histories
            // are never treated as a two-week absence. This login is a new event, not backfill.
            CompoundTag d=data(p);
            long last=d.getLong(LAST_LOGOUT);
            d.remove(LAST_LOGOUT);
            if (ZoneRules.returnAfterFortnight(last,System.currentTimeMillis()))
                award(p,"hidden/return_after_fortnight/1");
        }
        LAST_POSITION.put(p.getUUID(),new double[]{p.getX(),p.getZ(),zone(p),p.getY()});
        // A returning player can already qualify for dozens of milestones. The real
        // awards are persisted, but the synchronous vanilla/Discord announcement is muted.
        BACKFILL.set(true);
        try {
            restoreAwards(p);
            restoreGameTributes(p);
            int currentZone=zone(p);
            if (currentZone>0) award(p,"exploration/"+currentZone);
            restoreAllZones(p);
            settle(p);
        } finally { BACKFILL.remove(); }
    }
    private void onClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer target)) return;
        var original=event.getOriginal().getPersistentData();
        if (!original.contains(PERSISTED)) return;
        var source=original.getCompound(PERSISTED);
        if (!source.contains(DATA)) return;
        var root=target.getPersistentData();
        if (!root.contains(PERSISTED)) root.put(PERSISTED,new CompoundTag());
        root.getCompound(PERSISTED).put(DATA,source.getCompound(DATA).copy());
    }
    private void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid=event.getEntity().getUUID();
        if (event.getEntity() instanceof ServerPlayer p && realPlayer(p))
            data(p).putLong(LAST_LOGOUT,System.currentTimeMillis());
        ACTIVE_SESSIONS.remove(uuid);
        PHANTOM_BURSTS.remove(uuid);
        SESSIONS.remove(uuid);ZOMBIE_BURSTS.remove(uuid);FAKER_BURSTS.remove(uuid);TRIPLE_MODES.remove(uuid);CRAFTED_ITEMS.remove(uuid);LAST_POSITION.remove(uuid);LAST_KILLS.remove(uuid);LAST_DEATHS.remove(uuid);
    }
    private void onServerStopping(ServerStoppingEvent event) {
        // A clean server shutdown is also a logout. NeoForge fires this before final player saves.
        long now=System.currentTimeMillis();
        for (ServerPlayer p:event.getServer().getPlayerList().getPlayers())
            if (realPlayer(p)) data(p).putLong(LAST_LOGOUT,now);
        ACTIVE_SESSIONS.clear();
        PHANTOM_BURSTS.clear();
    }
    private static boolean realPlayer(ServerPlayer p) {
        return !(p instanceof net.neoforged.neoforge.common.util.FakePlayer);
    }
    private static void checkThreeTwelve(ServerPlayer p) {
        if (realPlayer(p) && ZoneRules.isThreeTwelve(java.time.Instant.now())
                && !done(p,"hidden/three_twelve/1"))
            award(p,"hidden/three_twelve/1");
    }
    private static void checkActiveSession(ServerPlayer p) {
        ZoneRules.ActiveSession session=ACTIVE_SESSIONS.get(p.getUUID());
        if (session==null) return;
        long duration=session.update(Util.getMillis(),p.getLastActionTime(),afkMillis);
        if (ZoneRules.activeHoursExceeded(duration,4)) award(p,"hidden/active_four_hours/1");
        if (ZoneRules.activeHoursExceeded(duration,8)) {
            award(p,"hidden/active_eight_hours/1");
            ACTIVE_SESSIONS.remove(p.getUUID());
        }
    }
    private static boolean zombie(Entity e) {return e!=null && e.getType().is(ZOMBIES);}
    private static String typeId(Entity e) {return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    private static int zone(Entity e) {return e.level().dimension().equals(Level.OVERWORLD)? ZoneRules.zone(e.getX(),e.getZ()):0;}
    private void onDeath(LivingDeathEvent event) {
        boolean downed=IntegrationHooks.consumeDownedDeath(event);
        if (event.isCanceled() || event.getEntity().level().isClientSide()) return;
        Entity victim=event.getEntity(), killer=event.getSource().getEntity();
        var source=event.getSource();
        long tick=victim.level().getGameTime();
        if (victim instanceof ServerPlayer p) {
            if (downed) recordExternal(p,"downed_death");
            int deaths=add(p,"deaths"); data(p).putInt("peaceful_ticks",0);
            data(p).putInt("hidden_zombie_survival_streak",0);
            data(p).putInt("rescue_streak",0);
            if (killer!=null && Set.of("undead_revamp2:thehorrors","zombie_extreme:zero_patient").contains(typeId(killer)))
                award(p,"hidden/the_part/1");
            ZOMBIE_BURSTS.remove(p.getUUID());
            FAKER_BURSTS.remove(p.getUUID());
            TRIPLE_MODES.remove(p.getUUID());
            PHANTOM_BURSTS.remove(p.getUUID());
            milestones(p,"death",deaths,ZoneRules.DEATHS);
            if (zombie(killer)) record(p,"zombie_death",500);
            if (killer!=null && typeId(killer).equals("alexsmobs:centipede_head")) record(p,"centipede_death",1);
            if (killer instanceof ServerPlayer && killer!=p) record(p,"player_death",1);
            if (source.is(DamageTypeTags.IS_FALL)) record(p,"fall_death",1);
            if (source.is(DamageTypes.DROWN)) record(p,"drown_death",1);
            if (realPlayer(p)) {
                String deprivation=deprivationDeath(source);
                if (deprivation!=null) record(p,deprivation,1);
            }
            if (source.is(DamageTypeTags.IS_FIRE)) record(p,"fire_death",1);
            if (killer!=null && killer!=p) {
                LAST_DEATHS.put(p.getUUID(),new Pair(killer.getUUID(),tick));
                if (matches(LAST_KILLS.remove(p.getUUID()),killer,tick)) {
                    LAST_DEATHS.remove(p.getUUID()); award(p,"hidden/mutual_death/1");
                }
            }
        }
        if (killer instanceof ServerPlayer p && p!=victim) {
            GunKillBridge.noteDeath(event.getEntity(),p,source);
            data(p).putInt("peaceful_ticks",0);
            if (matches(LAST_DEATHS.remove(p.getUUID()),victim,tick)) award(p,"hidden/mutual_death/1");
            else LAST_KILLS.put(p.getUUID(),new Pair(victim.getUUID(),tick));
            if (victim instanceof ServerPlayer opponent && p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && !opponent.isCreative() && !opponent.isSpectator()
                    && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)
                    && !(opponent instanceof net.neoforged.neoforge.common.util.FakePlayer))
                award(p,"hidden/gg/1");
            if (validSurvivor(p)) {
                // Phantom is not in our zombie tag; handle it before the zombie-only return.
                if (victim.getType()==EntityType.PHANTOM && !done(p,"hidden/phantom_nightmare/1")) {
                    var burst=PHANTOM_BURSTS.computeIfAbsent(p.getUUID(),k->new ArrayDeque<>());
                    if (ZoneRules.addWindowKill(burst,Util.getMillis(),30_000L,9)) {
                        award(p,"hidden/phantom_nightmare/1");
                        PHANTOM_BURSTS.remove(p.getUUID());
                    }
                }
                String victimId=typeId(victim);
                if (TRIBUTE_BOSSES.contains(victimId)) {
                    data(p).putBoolean("tribute_boss_"+victimId,true);
                    checkBossTribute(p);
                }
                if (victimId.equals("alexsmobs:centipede_head")
                        && (victim.isOnFire() || source.is(DamageTypeTags.IS_FIRE)))
                    award(p,"hidden/roasted_centipede/1");
            }
            if (victim.getType()==EntityType.VILLAGER) record(p,"villager_kill",1);
            if (victim.getType()==EntityType.ZOMBIE_VILLAGER) award(p,"hidden/zombie_villager_kill/1");
            if (!zombie(victim)) return;
            // Count confirmed C4 final blows, including a player's own last blast
            // if they died during the same explosion. Never rely on held items.
            if (realPlayer(p) && !p.isCreative() && !p.isSpectator()
                    && !done(p,"hidden/c4_zombie_kill/10") && C4KillBridge.isOwnedC4Explosion(source,p))
                record(p,"c4_zombie_kill",10);
            if (realPlayer(p) && !p.isCreative() && !p.isSpectator()
                    && !done(p,"hidden/rocket_zombie_kill/10")
                    && RocketKillBridge.isOwnedRocketProjectile(source.getDirectEntity(),p))
                record(p,"rocket_zombie_kill",10);
            if (source.is(DamageTypes.ARROW)
                    && (source.getDirectEntity() instanceof Arrow || source.getDirectEntity() instanceof SpectralArrow)
                    && ZoneRules.longRangeArrow(p.distanceToSqr(victim)))
                award(p,"hidden/long_range_arrow_kill/1");
            record(p,"zombie_survival_streak",50);
            if (data(p).getInt("hidden_zombie_survival_streak")>=100)
                award(p,"hidden/still_something/1");
            if (victim.isOnFire()) record(p,"burning_zombie_kill",25);
            if (validSurvivor(p)) {
                if (source.is(DamageTypeTags.IS_EXPLOSION)) {
                    add(p,"hidden_tribute_explosion");
                    if(data(p).getInt("hidden_tribute_explosion")>=10) award(p,"hidden/overkill/1");
                    noteTripleMode(p,2);
                } else if (source.is(DamageTypes.ARROW) && source.getDirectEntity() instanceof AbstractArrow) {
                    noteRangedKill(p);
                    noteTripleMode(p,1);
                } else if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity()==p
                        && p.getMainHandItem().is(MELEE)) {
                    noteTripleMode(p,0);
                }
            }
            if (victim.level().dimension().equals(Level.OVERWORLD)) {
                if (ZoneRules.fullMoonNight(victim.level().getDayTime())) record(p,"full_moon_zombie_kill",20);
                if (victim.level().isRainingAt(victim.blockPosition())) record(p,"rain_zombie_kill",10);
            }
            if (!done(p,"hidden/zombie_burst/5") && p.getServer()!=null) {
                var burst=ZOMBIE_BURSTS.computeIfAbsent(p.getUUID(),k->new ArrayDeque<>());
                long now=p.getServer().overworld().getGameTime();
                if (ZoneRules.addBurstKill(burst,now)) {
                    award(p,"hidden/zombie_burst/5");
                    ZOMBIE_BURSTS.remove(p.getUUID());
                }
            }
            int kills=add(p,"zombie_kills");
            if (kills<=10000 && kills%100==0) award(p,"zombie/"+kills);
            if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity()==p) {
                if (p.getMainHandItem().isEmpty()) record(p,"unarmed_zombie_kill",1,10,50);
                else if (p.getMainHandItem().is(MELEE)) record(p,"melee_zombie_kill",1000);
            }
            if (validSurvivor(p)) restoreCombatTributes(p);
            if (p.getHealth()<2.0F) record(p,"low_health_zombie_kill",1);
            if (!done(p,"hidden/faker/1") && p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)
                    && ZoneRules.fakerHealth(p.getHealth(),p.getMaxHealth()) && p.getServer()!=null) {
                var burst=FAKER_BURSTS.computeIfAbsent(p.getUUID(),k->new ArrayDeque<>());
                if (ZoneRules.addBurstKill(burst,p.getServer().overworld().getGameTime(),3)) {
                    award(p,"hidden/faker/1");
                    FAKER_BURSTS.remove(p.getUUID());
                }
            }
            if (zone(victim)==7 && zone(p)==7) record(p,"zone7_zombie_kill",1000);
        }
    }
    private static boolean matches(Pair pair,Entity entity,long tick) {
        return pair!=null && pair.other.equals(entity.getUUID()) && tick>=pair.tick && tick-pair.tick<=100;
    }
    private void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)) return;
        String block=BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()).toString();
        if (!GUAI.contains(block)) return;
        award(p,"hidden/guai_place/1");
        CompoundTag d=data(p);
        d.putBoolean("placed_"+block,true);
        if (GUAI.stream().allMatch(b->d.getBoolean("placed_"+b))) award(p,"hidden/guai_varieties/6");
    }
    private void onFinishUse(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack=e.getItem();
        long time=Math.floorMod(p.level().getDayTime(),24000L);
        if (stack.has(DataComponents.FOOD) && time>=17500 && time<=18500) award(p,"hidden/midnight_food/1");
        if (stack.is(ALCOHOL)) record(p,"alcohol",1,100);
        if (stack.is(MEDICAL)) record(p,"medical_use",1000);
    }
    private void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        // Respawn is not a disconnect; keep the real-player activity session by UUID.
        if (p.tickCount%20==0) {
            checkActiveSession(p);
            checkThreeTwelve(p);
        }
        if (!p.isAlive()) return;
        CompoundTag d=data(p);
        int quiet=d.getInt("peaceful_ticks");
        if (quiet<24000) {
            d.putInt("peaceful_ticks",quiet+1);
            if (quiet+1==24000) award(p,"hidden/peaceful_game_day/1");
        }
        if (p.tickCount%20!=0) return;
        // Exploration is based on current position, never the highest unlocked ring.
        int zone=zone(p);
        double[] previous=LAST_POSITION.get(p.getUUID());
        if (previous==null) previous=new double[]{p.getX(),p.getZ(),zone,p.getY()};
        boolean moved=Math.abs(previous[0]-p.getX())+Math.abs(previous[1]-p.getZ())>0.1;
        boolean movedVertically=Math.abs(previous[3]-p.getY())>0.1;
        if (zone>0 && (previous[2]!=zone || moved)) {
            award(p,"exploration/"+zone);
            restoreAllZones(p);
        }
        if ((moved || movedVertically) && p.level().dimension().equals(Level.OVERWORLD)
                && p.getY()>=300 && p.onGround() && !p.isSpectator() && !p.getAbilities().flying)
            award(p,"hidden/summit/1");
        if (moved || movedVertically || previous[2]!=zone || zone==0)
            LAST_POSITION.put(p.getUUID(),new double[]{p.getX(),p.getZ(),zone,p.getY()});
        if (p.tickCount%100==0) settle(p);
        Long start=SESSIONS.get(p.getUUID());
        if(start!=null && System.nanoTime()-start>=8L*60*60*1_000_000_000L) award(p,"hidden/session_hours/8");
    }
    private static void settle(ServerPlayer p) {
        checkSkill(p,"genetics","zonezero","genetics",ZoneRules.GENETICS);
        checkSkill(p,"guns","tacz_skill_tree","tacz",ZoneRules.GUNS);
        if(done(p,"genetics/46") && done(p,"guns/93")) award(p,"hidden/both_trees_full/1");
        if (validSurvivor(p)) {
            if(done(p,"genetics/46") || done(p,"guns/93")) award(p,"hidden/skill_arborist/1");
            checkVanillaTributes(p);
        }
        // Only count verified inventory holdings; never consume anything.
        long caps=0,boxes=0;
        for (int i=0;i<p.getInventory().getContainerSize();i++) {
            ItemStack stack=p.getInventory().getItem(i);
            if(stack.isEmpty()) continue;
            String item=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if(item.equals(CAP)) caps+=stack.getCount();
            else if(item.equals(BOX)) {
                boxes+=stack.getCount();
                caps+=(long)stack.getCount()*boxValue;
            }
        }
        for(int n:ZoneRules.ECONOMY) if(caps>=n) award(p,"economy/"+n);
        if (boxes>=100) award(p,"hidden/courier_bank/1");
        if (done(p,"hidden/all_zones/7") && done(p,"hidden/peaceful_game_day/1"))
            award(p,"hidden/listen_feel_think/1");
        if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
            if (p.level().dimension().equals(Level.OVERWORLD) && p.getY()>=300
                    && p.onGround() && !p.getAbilities().flying
                    && GUAI.contains(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString()))
                award(p,"hidden/little_rocket_man/1");
            // Only check once per settle (5 seconds); stop as soon as five nearby players qualify.
            if (!done(p,"hidden/with_friends/1") && p.getServer()!=null) {
                int nearby=0;
                for (ServerPlayer other:p.getServer().getPlayerList().getPlayers()) {
                    if (other==p || !other.isAlive() || other.isCreative() || other.isSpectator()
                            || other instanceof net.neoforged.neoforge.common.util.FakePlayer
                            || other.level()!=p.level() || p.distanceToSqr(other)>256) continue;
                    if (++nearby>=5) {
                        award(p,"hidden/with_friends/1");
                        break;
                    }
                }
            }
        }
        if(done(p,"death/1000") && done(p,"zombie/10000") && done(p,"genetics/46") && done(p,"guns/93"))
            award(p,"hidden/core_complete/1");
    }
    private static void restoreAllZones(ServerPlayer p) {
        for (int n=1;n<=7;n++) if (!done(p,"exploration/"+n)) return;
        award(p,"hidden/all_zones/7");
    }
    private static void restoreAwards(ServerPlayer p) {
        // Vanilla statistics are lifetime totals, so merge with max rather than
        // add (which would double-count every post-install event).
        CompoundTag d=data(p);
        int deaths=ZoneRules.mergeCounter(d.getInt("deaths"),p.getStats().getValue(Stats.CUSTOM,Stats.DEATHS));
        long historicalKills=0;
        for (EntityType<?> type:BuiltInRegistries.ENTITY_TYPE) {
            if(type.is(ZOMBIES)) historicalKills+=Math.max(0,p.getStats().getValue(Stats.ENTITY_KILLED,type));
        }
        int kills=ZoneRules.mergeCounter(d.getInt("zombie_kills"),(int)Math.min(Integer.MAX_VALUE,historicalKills));
        d.putInt("deaths",deaths);
        d.putInt("zombie_kills",kills);
        milestones(p,"death",deaths,ZoneRules.DEATHS);
        for(int n=100;n<=Math.min(kills,10000);n+=100) award(p,"zombie/"+n);
        for (var entry:EXTERNAL.entrySet()) restoreHidden(p,entry.getKey(),entry.getValue());
        restoreHidden(p,"zombie_death",500);
        restoreHidden(p,"c4_zombie_kill",10);
        restoreHidden(p,"rocket_zombie_kill",10);
        restoreHidden(p,"centipede_death",1);
        restoreHidden(p,"player_death",1);
        restoreHidden(p,"fall_death",1);
        restoreHidden(p,"drown_death",1);
        restoreHidden(p,"starvation_death",1);
        restoreHidden(p,"thirst_death",1);
        restoreHidden(p,"fire_death",1);
        restoreHidden(p,"unarmed_zombie_kill",1,10,50);
        restoreHidden(p,"melee_zombie_kill",1000);
        restoreHidden(p,"low_health_zombie_kill",1);
        restoreHidden(p,"zone7_zombie_kill",1000);
        restoreHidden(p,"alcohol",1,100);
        restoreHidden(p,"zombie_survival_streak",50);
        if (d.getInt("hidden_zombie_survival_streak")>=100) award(p,"hidden/still_something/1");
        if (d.getInt("rescue_streak")>=10) award(p,"hidden/no_one_left_behind/1");
        restoreHidden(p,"burning_zombie_kill",25);
        restoreHidden(p,"full_moon_zombie_kill",20);
        restoreHidden(p,"rain_zombie_kill",10);
        restoreHidden(p,"villager_kill",1);
        if (d.getInt("peaceful_ticks")>=24000) award(p,"hidden/peaceful_game_day/1");
        if (GUAI.stream().anyMatch(b->d.getBoolean("placed_"+b))) award(p,"hidden/guai_place/1");
        if (GUAI.stream().allMatch(b->d.getBoolean("placed_"+b))) award(p,"hidden/guai_varieties/6");
    }
    private static boolean validSurvivor(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator()
                && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer);
    }
    /** All tracking is player-local; no global entity scans on tick. */
    private static void restoreCombatTributes(ServerPlayer p) {
        CompoundTag d=data(p);
        if (d.getInt("hidden_gun_headshot_kill")>=50) award(p,"hidden/headshot_master/1");
        if (d.getInt("hidden_melee_zombie_kill")>=100) award(p,"hidden/melee_warrior/1");
        if (d.getInt("hidden_burning_zombie_kill")>=100) award(p,"hidden/frenzied_flame/1");
        if (d.getInt("hidden_zombie_survival_streak")>=300) award(p,"hidden/shura/1");
        if (d.getInt("hidden_tribute_explosion")>=10) award(p,"hidden/overkill/1");
        if (d.getInt("tribute_ranged")>=300) award(p,"hidden/ranged_soldier/1");
    }
    private static void noteRangedKill(ServerPlayer p) {
        if (!done(p,"hidden/ranged_soldier/1") && add(p,"tribute_ranged")>=300)
            award(p,"hidden/ranged_soldier/1");
    }
    /** GunKillBridge verifies the exact final-damage event; arrow kills are handled by LivingDeathEvent. */
    static void confirmedGunKill(ServerPlayer p,LivingEntity victim,net.minecraft.world.damagesource.DamageSource source) {
        if (validSurvivor(p) && zombie(victim) && !(source.getDirectEntity() instanceof AbstractArrow))
            noteRangedKill(p);
    }
    /** TaCZ can represent some projectile hits as player-direct damage for
        compatibility. Use only its independently confirmed final death mark
        and the event's original bullet; direct projectile kills were handled
        by onDeath and must not be counted twice. */
    static void confirmedPlayerDirectRocketKill(ServerPlayer p,LivingEntity victim,
            net.minecraft.world.damagesource.DamageSource source,Entity bullet) {
        if (source.getDirectEntity()==p && source.getEntity()==p
                && realPlayer(p) && !p.isCreative() && !p.isSpectator() && zombie(victim)
                && !done(p,"hidden/rocket_zombie_kill/10")
                && RocketKillBridge.isOwnedRocketProjectile(bullet,p))
            record(p,"rocket_zombie_kill",10);
    }
    private static void noteTripleMode(ServerPlayer p,int mode) {
        if (done(p,"hidden/triple_threat/1") || p.getServer()==null) return;
        long[] modes=TRIPLE_MODES.computeIfAbsent(p.getUUID(),k->new long[]{-1,-1,-1});
        if (ZoneRules.noteTripleMode(modes,mode,p.getServer().overworld().getGameTime())) {
            award(p,"hidden/triple_threat/1");
            TRIPLE_MODES.remove(p.getUUID());
        }
    }
    private static void checkBossTribute(ServerPlayer p) {
        if (done(p,"hidden/nightmare_end/1")) return;
        CompoundTag d=data(p);
        for (String key:TRIBUTE_BOSSES) {
            if(d.getBoolean("tribute_boss_"+key)) continue;
            // Missing optional mod IDs must never fall back to a default entity.
            boolean killed=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(key))
                .map(t->p.getStats().getValue(Stats.ENTITY_KILLED,t)>0).orElse(false);
            if(!killed) return;
            d.putBoolean("tribute_boss_"+key,true);
        }
        award(p,"hidden/nightmare_end/1");
    }
    private static void checkVanillaTributes(ServerPlayer p) {
        var stats=p.getStats();
        if (stats.getValue(Stats.CUSTOM,Stats.PLAY_RECORD)>0) award(p,"hidden/music_soothes/1");
        long cm=(long)stats.getValue(Stats.CUSTOM,Stats.WALK_ONE_CM)
                +stats.getValue(Stats.CUSTOM,Stats.SPRINT_ONE_CM)+stats.getValue(Stats.CUSTOM,Stats.CROUCH_ONE_CM);
        if (cm>=10_000_000L) award(p,"hidden/pathfinder/1");
        if (stats.getValue(Stats.CUSTOM,Stats.FISH_CAUGHT)>=100) award(p,"hidden/big_fish/1");
        long gold=(long)stats.getValue(Stats.BLOCK_MINED,Blocks.GOLD_ORE)
                +stats.getValue(Stats.BLOCK_MINED,Blocks.DEEPSLATE_GOLD_ORE)+stats.getValue(Stats.BLOCK_MINED,Blocks.NETHER_GOLD_ORE);
        if(gold>=64) award(p,"hidden/gold_rush/1");
        if(stats.getValue(Stats.CUSTOM,Stats.DAMAGE_BLOCKED_BY_SHIELD)>=5000) award(p,"hidden/iron_body/1");
    }
    private static Set<Item> priorCrafts(ServerPlayer p) {
        Set<Item> crafted=new HashSet<>();
        for (Item item:BuiltInRegistries.ITEM) {
            if (p.getStats().getValue(Stats.ITEM_CRAFTED,item)>0) {
                crafted.add(item);
                if (crafted.size()>=30) break;
            }
        }
        return crafted;
    }
    private void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !validSurvivor(p)
                || event.getCrafting().isEmpty() || done(p,"hidden/self_sufficient/1")) return;
        Set<Item> crafted=CRAFTED_ITEMS.computeIfAbsent(p.getUUID(),k->priorCrafts(p));
        crafted.add(event.getCrafting().getItem());
        if (crafted.size()>=30) {
            award(p,"hidden/self_sufficient/1");
            CRAFTED_ITEMS.remove(p.getUUID());
        }
    }
    private static void restoreGameTributes(ServerPlayer p) {
        if (!validSurvivor(p)) return;
        restoreCombatTributes(p);
        checkBossTribute(p);
        checkVanillaTributes(p);
        if (!done(p,"hidden/self_sufficient/1")) {
            Set<Item> crafted=priorCrafts(p);
            if (crafted.size()>=30) award(p,"hidden/self_sufficient/1");
            else CRAFTED_ITEMS.put(p.getUUID(),crafted);
        }
    }
    private static void restoreHidden(ServerPlayer p,String event,int...thresholds) {
        int count=data(p).getInt("hidden_"+event);
        milestones(p,"hidden/"+event,count,thresholds);
    }
    private static void checkSkill(ServerPlayer p,String path,String namespace,String category,int[] thresholds) {
        Integer actual=SkillsBridge.spent(p,namespace,category);
        if(actual==null || actual<0) return;
        var d=data(p); String key="skill_peak_"+path;
        // The old skill_base_* values intentionally excluded existing points.
        // Do not subtract them anymore; retain the highest confirmed actual total.
        int progress=ZoneRules.mergeCounter(d.getInt(key),actual);
        d.putInt(key,progress);
        milestones(p,path,progress,thresholds);
    }
    /** Called only by the server block-removal hook after actual successful destruction. */
    public static void barehandConcreteBroken(ServerPlayer p) {
        award(p,"hidden/barehand_concrete_break/1");
    }
    private static void milestones(ServerPlayer p,String path,int count,int[] thresholds) {
        for(int n:thresholds) {if(count<n) break;award(p,path+"/"+n);}
    }
    private static AdvancementHolder lookup(ServerPlayer p,String path) {
        var server=p.getServer();return server==null?null:server.getAdvancements().get(id(path));
    }
    private static boolean done(ServerPlayer p,String path) {
        var a=lookup(p,path);return a!=null && p.getAdvancements().getOrStartProgress(a).isDone();
    }
    private static void award(ServerPlayer p,String path) {
        var a=lookup(p,path);
        if(a==null || p.getAdvancements().getOrStartProgress(a).isDone()) return;
        if (!Boolean.TRUE.equals(BACKFILL.get())) {
            p.getAdvancements().award(a,"milestone");
            return;
        }
        DisplayInfo previous=SILENT_DISPLAY.get();
        SILENT_DISPLAY.set(a.value().display().orElse(null));
        try { p.getAdvancements().award(a,"milestone"); }
        finally {
            if (previous==null) SILENT_DISPLAY.remove(); else SILENT_DISPLAY.set(previous);
        }
    }
}
