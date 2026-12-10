# Military Core V3 native API evidence

The installed profile inventory is in the sibling `military-v3-preflight/inventory.json`. It records SHA-256, archive metadata, disabled JARs, launcher components, and log-derived runtime details. It also records 270 observed FML rows from the November 13 crash table as historical evidence. Examples of FML version drift include CustomNPCs `2.4` and Rewriter `0.1.0` despite the different version strings in their filenames. The Lab resolves to `D:/Forge Modding/RDP-V3/runtime/RDP-V3-Lab`.

| Capability | Installed owner and evidence | Candidate state |
| --- | --- | --- |
| Core civilization phases | Lab `rdpcore-1.0.0.jar`, SHA-256 `61A53437CF1582D9912F256CC9A7C30B235EDC9D39FB4A0858DB37D4BCEE7C34`, lacks `net.vas.rdpcore.api.PhenomenonAPI` in `javap`. | Isolated Core adds `civilizationPhases(World)` with descriptor `(Lnet/minecraft/world/World;)Lnet/minecraft/nbt/NBTTagCompound;`. Military validates the version and persists a monotonic view. Actual impact on sites remains open. |
| Authored placements | Lab `rdpchunkrewriter-1.0.0.jar`, SHA-256 `A7ADFBB420D9623EE0C6CECFA446ACAF41B20A1F1955C40D91BDE86159AA601E`, exposes `submit(World,NBTTagCompound)` and `status(World,UUID)`. | Isolated Rewriter restores `committedPlacements(World,int,int)`, descriptor `(Lnet/minecraft/world/World;II)Lnet/minecraft/nbt/NBTTagCompound;`. Consumer is limited to the verified farmstead mapping. |
| SCP encounters | Lab `scpcontroller-1.0.0.jar`, SHA-256 `E141FC066B06026048E6E53287D6EF4505B83DD9F564B9773860DE33F89DABCA`, exposes `spawnFromRDP` `(Lnet/minecraft/world/World;Ljava/lang/String;IDDDZ)Ljava/util/List;` and `rollbackFromRDP` `(Lnet/minecraft/world/World;Ljava/util/List;)V`. | V3 handoff disabled pending durable owner receipts. |
| Grim Eclipse | Lab Hyxcate 1.2.4, declared ID `nyx`, SHA-256 `6DE921808787C082103680FDE6D88EBB4F3D95ED4C6A1E8288F10C496B7A8345`. `de.ellpeck.nyx.capability.NyxWorld.get` is `(Lnet/minecraft/world/World;)Lde/ellpeck/nyx/capability/NyxWorld;`. The public `currentSolarEvent` field type is `Lde/ellpeck/nyx/event/solar/NyxSolarEvent;`. | Core observes `NyxEventGrimEclipse` through the pinned signature. Test coverage exercises admission and persistence. Runtime eclipse and Harvest are open. |
| Techguns, CustomNPCs | Installed `techguns` and `customnpcs`. V2 native targeting and campaign hooks remain the baseline. | V3 native faction relationships and personnel scenarios unverified. |
| HBM, McHeliCE, WarTech | Installed `hbm`, `mcheli`, `wartecmod`. V2 satellite access, vehicle checks, and recon hooks remain the baseline. | V3 manufacturing, native seat/control, and vehicle task lifecycle unverified. |
| GameStages, quest UI | Installed `gamestages` 2.0.123 and `ftbquests` 1202.9.0.15. | Legacy Better Questing remains conditional at runtime. New native reward reconciliation and FTB quest mirror are open. |
| SRP, structure library | Installed `srparasites` 1.10.7 and `tonistructures` 1.2.0. | V3 occupation signals and additional native structure mappings are open. |

## Layered air defense native inspection 2026-12-09

Signatures below were obtained from the installed Lab archives with Java 8 javap -p -s. Bytecode call sites are retained under .gradle/layered-air-defense. This is static API evidence. Runtime acceptance remains pending.

### wartechJar

Archive `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\WarTech-Reforged-1.12.2-NTM-CE-2.1.0-garrison-dev148.jar`. SHA-256 `72F2B2E7E9694D70B70EB663F600F56A8166429C11E936596F80626B00CF963E`.
Command `javap -p -s -classpath "D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\WarTech-Reforged-1.12.2-NTM-CE-2.1.0-garrison-dev148.jar" <classes listed below>`.
```text
Compiled from "EntityCustomUav.java"
public final class com.wartec.wartecmod.port.entity.EntityCustomUav extends com.wartec.wartecmod.port.entity.EntityWarTechBase implements com.wartec.wartecmod.port.integration.AircraftCountermeasure,net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData {
  private static final int READY;
    descriptor: I
  private static final int TAKEOFF;
    descriptor: I
  private static final int OUTBOUND;
    descriptor: I
  private static final int LOITER;
    descriptor: I
  private static final int RETURN;
    descriptor: I
  private static final int LANDING;
    descriptor: I
  private static final int CRASHED;
    descriptor: I
  private static final int REMOTE;
    descriptor: I
  private static final int LOST_CONTROL;
    descriptor: I
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> AIRFRAME_KIND;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> BUILD_NAME;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<net.minecraft.item.ItemStack> VENTRAL_STORE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> WRECK_LANDED;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private com.wartec.wartecmod.port.uav.UavBuild build;
    descriptor: Lcom/wartec/wartecmod/port/uav/UavBuild;
  private com.wartec.wartecmod.port.uav.UavStats stats;
    descriptor: Lcom/wartec/wartecmod/port/uav/UavStats;
  private com.wartec.wartecmod.port.uav.UavMission mission;
    descriptor: Lcom/wartec/wartecmod/port/uav/UavMission;
  private com.wartec.wartecmod.port.uav.UavReconReport reconReport;
    descriptor: Lcom/wartec/wartecmod/port/uav/UavReconReport;
  private int missionIndex;
    descriptor: I
  private int loiterTicksRemaining;
    descriptor: I
  private int reconSweepCursor;
    descriptor: I
  private double homeX;
    descriptor: D
  private double homeY;
    descriptor: D
  private double homeZ;
    descriptor: D
  private float homeYaw;
    descriptor: F
  private boolean homeInitialized;
    descriptor: Z
  private int stateTicks;
    descriptor: I
  private int flares;
    descriptor: I
  private boolean payloadReleased;
    descriptor: Z
  private boolean remoteAirborne;
    descriptor: Z
  private boolean launchAssisted;
    descriptor: Z
  private boolean detonationStarted;
    descriptor: Z
  private float lostControlYawRate;
    descriptor: F
  private java.lang.String remoteController;
    descriptor: Ljava/lang/String;
  private float remoteDesiredYaw;
    descriptor: F
  private float remoteDesiredPitch;
    descriptor: F
  private float remoteThrottle;
    descriptor: F
  private int remoteLastInputTick;
    descriptor: I
  private int remoteWeaponCooldown;
    descriptor: I
  private int countermeasureCooldown;
    descriptor: I
  private int countermeasureActiveTicks;
    descriptor: I
  private boolean remotePresenceActive;
    descriptor: Z
  private double anchorX;
    descriptor: D
  private double anchorY;
    descriptor: D
  private double anchorZ;
    descriptor: D
  private float anchorYaw;
    descriptor: F
  private float anchorPitch;
    descriptor: F
  private boolean anchorNoClip;
    descriptor: Z
  private boolean anchorInvisible;
    descriptor: Z
  private boolean anchorDisableDamage;
    descriptor: Z
  private boolean anchorAllowFlying;
    descriptor: Z
  private boolean anchorFlying;
    descriptor: Z
  private double clientTargetX;
    descriptor: D
  private double clientTargetY;
    descriptor: D
  private double clientTargetZ;
    descriptor: D
  private float clientTargetYaw;
    descriptor: F
  private float clientTargetPitch;
    descriptor: F
  private int clientInterpolationTicks;
    descriptor: I
  private int goAroundTicks;
    descriptor: I
  private int landingPhase;
    descriptor: I
  private boolean wreckLanded;
    descriptor: Z
  private boolean crashImpactHandled;
    descriptor: Z
  private boolean cruiseWithdrawing;
    descriptor: Z
  private boolean cruiseTargetImportManual;
    descriptor: Z
  private boolean loadingCruiseTargets;
    descriptor: Z
  private final com.wartec.wartecmod.port.cruise.CruiseAirLaunch$Maneuver cruiseEgress;
    descriptor: Lcom/wartec/wartecmod/port/cruise/CruiseAirLaunch$Maneuver;
  private final com.wartec.wartecmod.port.cruise.CruiseCarrierApproach cruiseDeparture;
    descriptor: Lcom/wartec/wartecmod/port/cruise/CruiseCarrierApproach;
  private final com.wartec.wartecmod.port.entity.AutonomousFlightPlan routePlan;
    descriptor: Lcom/wartec/wartecmod/port/entity/AutonomousFlightPlan;
  private final com.wartec.wartecmod.port.entity.SalvoFlightPlan salvoPlan;
    descriptor: Lcom/wartec/wartecmod/port/entity/SalvoFlightPlan;
  private final com.wartec.wartecmod.port.cruise.CruiseNavigation$State routeNavigation;
    descriptor: Lcom/wartec/wartecmod/port/cruise/CruiseNavigation$State;
  private net.minecraft.util.math.Vec3d routeAim;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private net.minecraft.util.math.Vec3d routeGoal;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private double cargoGroundLift;
    descriptor: D
  private com.wartec.wartecmod.port.planning.TeamIntelData planningIntel;
    descriptor: Lcom/wartec/wartecmod/port/planning/TeamIntelData;
  public boolean isWreckLanded();
    descriptor: ()Z

  public com.wartec.wartecmod.port.entity.EntityCustomUav(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  protected void func_70088_a();
    descriptor: ()V

  public void func_70071_h_();
    descriptor: ()V

  public void func_180426_a(double, double, double, float, float, int, boolean);
    descriptor: (DDDFFIZ)V

  private void updateClientInterpolation();
    descriptor: ()V

  public void configure(com.wartec.wartecmod.port.uav.UavBuild, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavBuild;Lnet/minecraft/entity/player/EntityPlayer;)V

  public void configure(com.wartec.wartecmod.port.uav.UavBuild, com.wartec.wartecmod.port.uav.UavMission, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavBuild;Lcom/wartec/wartecmod/port/uav/UavMission;Lnet/minecraft/entity/player/EntityPlayer;)V

  public void configure(com.wartec.wartecmod.port.uav.UavBuild, com.wartec.wartecmod.port.uav.UavMission, com.wartec.wartecmod.port.uav.UavReconReport, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavBuild;Lcom/wartec/wartecmod/port/uav/UavMission;Lcom/wartec/wartecmod/port/uav/UavReconReport;Lnet/minecraft/entity/player/EntityPlayer;)V

  public com.wartec.wartecmod.port.uav.UavBuild getBuild();
    descriptor: ()Lcom/wartec/wartecmod/port/uav/UavBuild;

  public com.wartec.wartecmod.port.uav.UavStats getUavStats();
    descriptor: ()Lcom/wartec/wartecmod/port/uav/UavStats;

  public com.wartec.wartecmod.port.uav.UavMission getMission();
    descriptor: ()Lcom/wartec/wartecmod/port/uav/UavMission;

  public com.wartec.wartecmod.port.uav.UavReconReport getReconReport();
    descriptor: ()Lcom/wartec/wartecmod/port/uav/UavReconReport;

  public com.wartec.wartecmod.port.planning.TeamIntelData planningIntel();
    descriptor: ()Lcom/wartec/wartecmod/port/planning/TeamIntelData;

  public boolean planningCanTransmit();
    descriptor: ()Z

  public int getMissionIndex();
    descriptor: ()I

  public void restoreOperationalState(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public com.wartec.wartecmod.port.uav.UavAirframe getAirframeType();
    descriptor: ()Lcom/wartec/wartecmod/port/uav/UavAirframe;

  private void syncBuildIdentity();
    descriptor: ()V

  private void configureDimensions(com.wartec.wartecmod.port.uav.UavAirframe);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavAirframe;)V

  public void setLegacyState(int);
    descriptor: (I)V

  public com.wartec.wartecmod.port.entity.WarTechEntityType getEntityType();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/WarTechEntityType;

  public com.hbm.api.entity.IRadarDetectable$RadarTargetType getTargetType();
    descriptor: ()Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;

  protected void serverTick(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V

  private void initializeHome();
    descriptor: ()V

  private void launchAutonomous();
    descriptor: ()V

  public boolean launchFromChain(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private void tickTakeoff();
    descriptor: ()V

  public boolean planningLinkAvailable(double, double, double);
    descriptor: (DDD)Z

  public boolean planningTaskCompleted(java.util.UUID);
    descriptor: (Ljava/util/UUID;)Z

  public void revokePlanning(java.util.UUID, boolean);
    descriptor: (Ljava/util/UUID;Z)V

  public boolean planningOrder(com.wartec.wartecmod.port.planning.PlanningCommand, com.wartec.wartecmod.port.planning.AttackOperation$Step);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;Lcom/wartec/wartecmod/port/planning/AttackOperation$Step;)Z

  private boolean planningOrbit();
    descriptor: ()Z

  private void tickOutbound();
    descriptor: ()V

  private void tickLoiter();
    descriptor: ()V

  private void tickMissionOutbound();
    descriptor: ()V

  private void tickMissionLoiter();
    descriptor: ()V

  private void performReconObservation(int, int, int);
    descriptor: (III)V

  private void surveyTerrain(int, int, com.wartec.wartecmod.port.uav.UavPartDefinition);
    descriptor: (IILcom/wartec/wartecmod/port/uav/UavPartDefinition;)V

  private void scanReconContacts(int, int, int, com.wartec.wartecmod.port.uav.UavPartDefinition);
    descriptor: (IIILcom/wartec/wartecmod/port/uav/UavPartDefinition;)V

  private boolean sensorCanSee(com.wartec.wartecmod.port.uav.UavPartDefinition, net.minecraft.entity.Entity);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavPartDefinition;Lnet/minecraft/entity/Entity;)Z

  private static int reconContactType(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static int reconRelation(int, boolean, java.lang.String, java.lang.String);
    descriptor: (IZLjava/lang/String;Ljava/lang/String;)I

  private void advanceMission();
    descriptor: ()V

  private void finishMission();
    descriptor: ()V

  private void applyCurrentMissionTarget();
    descriptor: ()V

  private void tickReturn();
    descriptor: ()V

  private void tickLanding();
    descriptor: ()V

  private void completeLanding();
    descriptor: ()V

  private void tickCombatCrash();
    descriptor: ()V

  private void finishCombatCrash(int);
    descriptor: (I)V

  private void beginGoAround();
    descriptor: ()V

  private void tickRemote();
    descriptor: ()V

  private boolean isDataLinkJammed();
    descriptor: ()Z

  private void handleLinkLoss(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  private void tickLostControl();
    descriptor: ()V

  private int controllerTier();
    descriptor: ()I

  private void guideMissionTo(double, double, double, double);
    descriptor: (DDDD)V

  private void guideMissionTo(double, double, double, double, boolean);
    descriptor: (DDDDZ)V

  private boolean routeRay(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Z

  private void guideTo(double, double, double, double);
    descriptor: (DDDD)V

  private void guideKamikazeStrike(double, double, double, double);
    descriptor: (DDDD)V

  private double safeCruiseAltitude(double, double, double, double);
    descriptor: (DDDD)D

  private boolean isLandingZoneClear();
    descriptor: ()Z

  private boolean isLandingApproachClear(double, double);
    descriptor: (DD)Z

  public net.minecraft.item.ItemStack getCruiseStore();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public boolean hasCruiseStore();
    descriptor: ()Z

  private boolean otherWeaponSlotsEmpty();
    descriptor: ()Z

  private boolean allWeaponSlotsEmpty();
    descriptor: ()Z

  public void func_70296_d();
    descriptor: ()V

  public void func_174888_l();
    descriptor: ()V

  public void func_184206_a(net.minecraft.network.datasync.DataParameter<?>);
    descriptor: (Lnet/minecraft/network/datasync/DataParameter;)V

  public boolean isPayloadSlotAvailable(int);
    descriptor: (I)Z

  public void setGuidanceTarget(double, double, double);
    descriptor: (DDD)V

  public void clearGuidanceTarget();
    descriptor: ()V

  public boolean importCruiseTargets(boolean);
    descriptor: (Z)Z

  private net.minecraft.item.ItemStack preparedCruiseStore();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public double getCruiseAimingRange();
    descriptor: ()D

  public double getCargoGroundLift();
    descriptor: ()D

  public double getCruiseReleaseRange();
    descriptor: ()D

  private void tickCruiseAttack(boolean);
    descriptor: (Z)V

  private boolean repositionCruise(net.minecraft.util.math.Vec3d, double, double, boolean, boolean);
    descriptor: (Lnet/minecraft/util/math/Vec3d;DDZZ)Z

  private boolean releaseCruiseStore(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private net.minecraft.util.math.Vec3d cruiseReleasePosition(com.wartec.wartecmod.port.cruise.CruiseBuild);
    descriptor: (Lcom/wartec/wartecmod/port/cruise/CruiseBuild;)Lnet/minecraft/util/math/Vec3d;

  private boolean releasePayload();
    descriptor: ()Z

  private int selectedPayloadType();
    descriptor: ()I

  private double customReleaseRange(int);
    descriptor: (I)D

  private boolean isAlignedWithTarget(double, double);
    descriptor: (DD)Z

  private int firstPayloadSlot();
    descriptor: ()I

  private void detonateWarhead();
    descriptor: ()V

  private void detonateWarheadScoped();
    descriptor: ()V

  public boolean func_184230_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  public boolean handleLegacyGuiAction(int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean repairAtServicePanel(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private void selectNextLoadedPayload();
    descriptor: ()V

  private void sendReconSummary(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void downloadReconReport(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void salvageCustomUav(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private int firstEmptyPayloadSlot();
    descriptor: ()I

  public boolean beginRemoteControl(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void handleRemoteInput(net.minecraft.entity.player.EntityPlayer, float, float, float, float, float, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;FFFFFI)V

  public boolean deployFlaresForThreat();
    descriptor: ()Z

  private boolean consumeLoadedFlare();
    descriptor: ()Z

  public boolean tryDeployFlares(int);
    descriptor: (I)Z

  private void emitCountermeasures(boolean);
    descriptor: (Z)V

  public boolean beginCombatCrash();
    descriptor: ()Z

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  private void endRemoteControl(boolean);
    descriptor: (Z)V

  private net.minecraft.entity.player.EntityPlayer findRemoteController();
    descriptor: ()Lnet/minecraft/entity/player/EntityPlayer;

  private void beginRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void maintainRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void restoreRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public int getRemoteVehicleType();
    descriptor: ()I

  public void setLaunchAssisted(boolean);
    descriptor: (Z)V

  public float getRemoteThrottle();
    descriptor: ()F

  public boolean isRemoteAirborne();
    descriptor: ()Z

  public int getEnergyCapacity();
    descriptor: ()I

  public int getMissionRange();
    descriptor: ()I

  public boolean needsFlightChunkTicket();
    descriptor: ()Z

  public int getLinkRange();
    descriptor: ()I

  public int getFlareCount();
    descriptor: ()I

  public int getHealthPercent();
    descriptor: ()I

  public float getHealthCapacity();
    descriptor: ()F

  private float getMaximumUavHealth();
    descriptor: ()F

  public java.lang.String getFleetStateName();
    descriptor: ()Ljava/lang/String;

  public boolean commandReturn(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void sendFleetReconReport(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public int getDistanceFromLaunch();
    descriptor: ()I

  public int getPackedPayloadCounts();
    descriptor: ()I

  public java.lang.String getSelectedHardpointName();
    descriptor: ()Ljava/lang/String;

  public int getHardpointCount();
    descriptor: ()I

  public boolean isPayloadCompatible(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public boolean hasStrikeWarhead();
    descriptor: ()Z

  private boolean isKamikaze();
    descriptor: ()Z

  private java.lang.String statusText();
    descriptor: ()Ljava/lang/String;

  private java.lang.String stateName();
    descriptor: ()Ljava/lang/String;

  private int terrainHeight(double, double);
    descriptor: (DD)I

  private static double blend(double, double, double);
    descriptor: (DDD)D

  private static float turnTowardAngle(float, float, float);
    descriptor: (FFF)F

  private static void tellKey(net.minecraft.entity.player.EntityPlayer, java.lang.String, java.lang.Object...);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;[Ljava/lang/Object;)V

  private static void tell(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  private void configureVisualAfterLoad();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  private void lambda$processInitialInteract$1(net.minecraft.entity.player.EntityPlayer, boolean, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ZLnet/minecraft/util/math/BlockPos;)V

  private boolean lambda$routeRay$0(java.lang.Integer, java.lang.Integer);
    descriptor: (Ljava/lang/Integer;Ljava/lang/Integer;)Z

  static boolean access$000(com.wartec.wartecmod.port.entity.EntityCustomUav, net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityCustomUav;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Z

  static int access$100(com.wartec.wartecmod.port.entity.EntityCustomUav, double, double);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityCustomUav;DD)I

  static {};
    descriptor: ()V
}
Compiled from "EntityModernVehicle.java"
public final class com.wartec.wartecmod.port.entity.EntityModernVehicle extends com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle {
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> DEPLOY;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> TURRET;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> CAP_SLOT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> CAP_TICKS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> QUEUED;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<net.minecraft.nbt.NBTTagCompound> VISUAL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<net.minecraft.nbt.NBTTagCompound> TARGETS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private final net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> stores;
    descriptor: Lnet/minecraft/util/NonNullList;
  private final java.util.Deque<com.wartec.wartecmod.port.entity.EntityModernVehicle$ShotOrder> queue;
    descriptor: Ljava/util/Deque;
  private int reload;
    descriptor: I
  private int cooldown;
    descriptor: I
  private int shotSerial;
    descriptor: I
  private int pendingTarget;
    descriptor: I
  private int importRevision;
    descriptor: I
  private int capHold;
    descriptor: I
  private long queueDeadline;
    descriptor: J
  private float previousTurretYaw;
    descriptor: F
  private float shownTurretYaw;
    descriptor: F
  private float previousCapTicks;
    descriptor: F
  private float shownCapTicks;
    descriptor: F
  public void func_70071_h_();
    descriptor: ()V

  public float getTurretYaw(float);
    descriptor: (F)F

  public float traverseSpeed();
    descriptor: ()F

  public com.wartec.wartecmod.port.entity.EntityModernVehicle(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public com.wartec.wartecmod.port.entity.EntityModernVehicle(net.minecraft.world.World, com.wartec.wartecmod.port.entity.ModernVehicleProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;)V

  protected void func_70088_a();
    descriptor: ()V

  public com.wartec.wartecmod.port.entity.ModernVehicleProfile modernProfile();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  public float getDeployment();
    descriptor: ()F

  public float getTurretYaw();
    descriptor: ()F

  public int getCapSlot();
    descriptor: ()I

  public float getCapSeconds();
    descriptor: ()F

  public float getCapSeconds(float);
    descriptor: (F)F

  public int getQueuedShots();
    descriptor: ()I

  public int getReloadTicks();
    descriptor: ()I

  public int targetCount();
    descriptor: ()I

  public boolean hasTarget(int);
    descriptor: (I)Z

  public net.minecraft.util.math.BlockPos getTarget(int);
    descriptor: (I)Lnet/minecraft/util/math/BlockPos;

  public int getAreaRadius();
    descriptor: ()I

  public int getTargetRevision(int);
    descriptor: (I)I

  public boolean isLoaded(int);
    descriptor: (I)Z

  public int loadedCount();
    descriptor: ()I

  public boolean canOperate(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean canRemoteOperate(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isDefenseVehicle();
    descriptor: ()Z

  public int getRequiredInterceptorTier();
    descriptor: ()I

  public int getDefenseEngagementRange();
    descriptor: ()I

  public int getBatterySlot();
    descriptor: ()I

  public int getEnergyCapacity();
    descriptor: ()I

  public boolean programTarget(net.minecraft.entity.player.EntityPlayer, int, int, int, int, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;IIIII)Z

  private boolean setTarget(net.minecraft.entity.player.EntityPlayer, int, int, int, int, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;IIIII)Z

  private void writeTarget(int, int, int, int, int);
    descriptor: (IIIII)V

  public boolean importTarget(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Z

  protected void serverTick(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V

  private void charge();
    descriptor: ()V

  private int liveFlights(boolean);
    descriptor: (Z)I

  private void tickQueue();
    descriptor: ()V

  private void tickDefense();
    descriptor: ()V

  private net.minecraft.entity.Entity reserveDefenseTarget();
    descriptor: ()Lnet/minecraft/entity/Entity;

  private boolean eligible(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private long launcherKey();
    descriptor: ()J

  public net.minecraft.nbt.NBTTagCompound commandDefenseTelemetry();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  private void launchInterceptor(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  private void launchEffects(com.wartec.wartecmod.port.entity.ModernLaunchGeometry$Shot);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernLaunchGeometry$Shot;)V

  private void releasePending();
    descriptor: ()V

  private void syncStores();
    descriptor: ()V

  private void syncQueue();
    descriptor: ()V

  private boolean holdQueueChunks();
    descriptor: ()Z

  private boolean aimAt(double, double);
    descriptor: (DD)Z

  private void cancelQueue();
    descriptor: ()V

  public boolean hasGroundSupport();
    descriptor: ()Z

  public boolean handleLegacyGuiAction(int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean beginSalvo(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Z

  public boolean acceptArtilleryDesignatorTarget(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean func_184230_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  private static void tell(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  public java.lang.String readiness();
    descriptor: ()Ljava/lang/String;

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_191420_l();
    descriptor: ()Z

  public net.minecraft.item.ItemStack func_70301_a(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70298_a(int, int);
    descriptor: (II)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70304_b(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public void func_70299_a(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)V

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public int func_70297_j_();
    descriptor: ()I

  public void func_174888_l();
    descriptor: ()V

  public void destroyByAntiRadiationMissile();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public net.minecraft.util.math.AxisAlignedBB func_184177_bl();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void revokePlanning(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public boolean planningOrder(com.wartec.wartecmod.port.planning.PlanningCommand, com.wartec.wartecmod.port.planning.AttackOperation$Action, net.minecraft.util.math.BlockPos, int, int, int);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;Lcom/wartec/wartecmod/port/planning/AttackOperation$Action;Lnet/minecraft/util/math/BlockPos;III)Z

  private static boolean lambda$revokePlanning$6(java.util.UUID, com.wartec.wartecmod.port.entity.EntityModernVehicle$ShotOrder);
    descriptor: (Ljava/util/UUID;Lcom/wartec/wartecmod/port/entity/EntityModernVehicle$ShotOrder;)Z

  private void lambda$processInitialInteract$5(net.minecraft.entity.player.EntityPlayer, int, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/util/math/BlockPos;)V

  private boolean lambda$holdQueueChunks$4();
    descriptor: ()Z

  private boolean lambda$holdQueueChunks$3();
    descriptor: ()Z

  private boolean lambda$serverTick$2(com.wartec.wartecmod.port.entity.EntityModernVehicle$ShotOrder);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityModernVehicle$ShotOrder;)Z

  private void lambda$importTarget$1(net.minecraft.entity.player.EntityPlayer, int, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$importTarget$0(net.minecraft.entity.player.EntityPlayer, int, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/item/ItemStack;)Z

  static {};
    descriptor: ()V
}
Compiled from "EntityWarTechMissile.java"
public class com.wartec.wartecmod.port.entity.EntityWarTechMissile extends com.wartec.wartecmod.port.entity.EntityWarTechBase implements com.wartec.wartecmod.port.entity.TelLaunchOrigin$Rocket,net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData {
  private final com.wartec.wartecmod.port.entity.TelLaunchOrigin telOrigin;
    descriptor: Lcom/wartec/wartecmod/port/entity/TelLaunchOrigin;
  private static final double GERAN_MODEL_BOTTOM_OFFSET;
    descriptor: D
  private static final double GERAN_MAXIMUM_TURN_RATE;
    descriptor: D
  private static final double GERAN_YAW_ERROR_GAIN;
    descriptor: D
  private static final double GERAN_TURN_DECAY;
    descriptor: D
  private static final double GERAN_TURN_RESPONSE;
    descriptor: D
  private static final double GERAN_PITCH_RESPONSE;
    descriptor: D
  private static final double GERAN_HORIZONTAL_RESPONSE;
    descriptor: D
  private static final double GERAN_VERTICAL_RESPONSE;
    descriptor: D
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> MISSILE_SPECIFICATION;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> FLIGHT_STAGE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private int trackedEntityId;
    descriptor: I
  private boolean trackingRegistered;
    descriptor: Z
  private boolean flightInitialized;
    descriptor: Z
  private boolean telBallisticLaunch;
    descriptor: Z
  private int telFlightTicks;
    descriptor: I
  private net.minecraft.util.math.Vec3d telFlightStart;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private int startX;
    descriptor: I
  private int startY;
    descriptor: I
  private int startZ;
    descriptor: I
  private int targetX;
    descriptor: I
  private int targetY;
    descriptor: I
  private int targetZ;
    descriptor: I
  private boolean hasVlsExhaust;
    descriptor: Z
  private int vlsExhaustX;
    descriptor: I
  private int vlsExhaustY;
    descriptor: I
  private int vlsExhaustZ;
    descriptor: I
  private int velocity;
    descriptor: I
  private boolean flightStepPending;
    descriptor: Z
  private static final net.minecraft.network.datasync.DataParameter<net.minecraft.nbt.NBTTagCompound> MODERN_VISUAL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> MODERN_AGE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private double range;
    descriptor: D
  private com.wartec.wartecmod.port.entity.ModernFlightPath modernPath;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernFlightPath;
  private net.minecraft.util.math.Vec3d modernStart;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private net.minecraft.util.math.Vec3d modernDirection;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private int modernFlightTicks;
    descriptor: I
  private double transformationPointVector;
    descriptor: D
  private double startSonicSpeed;
    descriptor: D
  private double decelY;
    descriptor: D
  private double accelXZ;
    descriptor: D
  private double separationVector;
    descriptor: D
  private double startMach15;
    descriptor: D
  private int legacyHealth;
    descriptor: I
  private boolean combatCrashing;
    descriptor: Z
  private boolean crashResolved;
    descriptor: Z
  private int combatCrashTicks;
    descriptor: I
  private int combatCrashOutcome;
    descriptor: I
  private int combatAirburstTick;
    descriptor: I
  private double plannedCruiseY;
    descriptor: D
  private int targetGroundY;
    descriptor: I
  private boolean approachCommitted;
    descriptor: Z
  private boolean descentPathClear;
    descriptor: Z
  private boolean remoteMission;
    descriptor: Z
  private java.lang.String remoteController;
    descriptor: Ljava/lang/String;
  private float remoteDesiredYaw;
    descriptor: F
  private float remoteDesiredPitch;
    descriptor: F
  private float remoteThrottle;
    descriptor: F
  private double remoteTurnRate;
    descriptor: D
  private int remoteSteering;
    descriptor: I
  private int remoteLastInputTick;
    descriptor: I
  private int remoteControlStartTick;
    descriptor: I
  private boolean remoteLaunchSafetyActive;
    descriptor: Z
  private boolean remotePresenceActive;
    descriptor: Z
  private double remoteAnchorX;
    descriptor: D
  private double remoteAnchorY;
    descriptor: D
  private double remoteAnchorZ;
    descriptor: D
  private float remoteAnchorYaw;
    descriptor: F
  private float remoteAnchorPitch;
    descriptor: F
  private boolean remoteAnchorNoClip;
    descriptor: Z
  private boolean remoteAnchorInvisible;
    descriptor: Z
  private boolean remoteAnchorDisableDamage;
    descriptor: Z
  private boolean remoteAnchorAllowFlying;
    descriptor: Z
  private boolean remoteAnchorFlying;
    descriptor: Z
  private java.lang.String remoteRestorePlayer;
    descriptor: Ljava/lang/String;
  private int remoteRestoreTicks;
    descriptor: I
  private net.minecraft.util.math.BlockPos lastImpactBlock;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private boolean airLaunched;
    descriptor: Z
  private double airStartX;
    descriptor: D
  private double airStartZ;
    descriptor: D
  private double airRange;
    descriptor: D
  private double routeLateral;
    descriptor: D
  private double routeWave;
    descriptor: D
  private double routePhase;
    descriptor: D
  private int emitterId;
    descriptor: I
  private double lastEmitterX;
    descriptor: D
  private double lastEmitterY;
    descriptor: D
  private double lastEmitterZ;
    descriptor: D
  private long lastSignalTick;
    descriptor: J
  private int searchX;
    descriptor: I
  private int searchZ;
    descriptor: I
  private double antiRadiationLateral;
    descriptor: D
  private double antiRadiationWave;
    descriptor: D
  private double antiRadiationLoft;
    descriptor: D
  private double asatAcceleration;
    descriptor: D
  private int satelliteId;
    descriptor: I
  private int nuclearInterceptorActivation;
    descriptor: I
  private double flightDistance;
    descriptor: D
  private net.minecraft.util.math.Vec3d previousFlightPosition;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public com.wartec.wartecmod.port.entity.TelLaunchOrigin getTelLaunchOrigin();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/TelLaunchOrigin;

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public com.wartec.wartecmod.port.entity.EntityWarTechMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public com.wartec.wartecmod.port.entity.EntityWarTechMissile(net.minecraft.world.World, com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V

  public com.wartec.wartecmod.port.entity.EntityWarTechMissile(net.minecraft.world.World, com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/content/MissileProfile;)V

  protected void func_70088_a();
    descriptor: ()V

  public void func_70071_h_();
    descriptor: ()V

  public com.wartec.wartecmod.port.entity.WarTechEntityType getEntityType();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/WarTechEntityType;

  public final void setMissileProfile(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)V

  private void refreshMissileDimensions();
    descriptor: ()V

  public net.minecraft.nbt.NBTTagCompound getModernVisual();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public boolean hasModernVisual();
    descriptor: ()Z

  public int getModernAge();
    descriptor: ()I

  public void configureModernVisual(float[], boolean, net.minecraft.util.math.Vec3d, float);
    descriptor: ([FZLnet/minecraft/util/math/Vec3d;F)V

  public void configureModernExit(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;I)V

  public void configureSamVisual(float[], net.minecraft.util.math.Vec3d, float);
    descriptor: ([FLnet/minecraft/util/math/Vec3d;F)V

  public void func_184206_a(net.minecraft.network.datasync.DataParameter<?>);
    descriptor: (Lnet/minecraft/network/datasync/DataParameter;)V

  public com.wartec.wartecmod.port.content.MissileProfile getMissileProfile();
    descriptor: ()Lcom/wartec/wartecmod/port/content/MissileProfile;

  public com.wartec.wartecmod.port.entity.LegacyMissileSpecification getMissileSpecification();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/LegacyMissileSpecification;

  public int getFlightStage();
    descriptor: ()I

  public boolean func_70112_a(double);
    descriptor: (D)Z

  public com.hbm.api.entity.IRadarDetectable$RadarTargetType getTargetType();
    descriptor: ()Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;

  protected void serverTick(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V

  private void tickModernMissile(com.wartec.wartecmod.port.entity.ModernMissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;)V

  public net.minecraft.util.math.Vec3d predictAirDefensePosition(int);
    descriptor: (I)Lnet/minecraft/util/math/Vec3d;

  public int airDefenseFlightTicksRemaining();
    descriptor: ()I

  private void initializeFlightPlan();
    descriptor: ()V

  public void configureLegacyGroundLaunch(int, int, int);
    descriptor: (III)V

  public void configureTelLaunch(int, int, int);
    descriptor: (III)V

  public void configureVlsExhaust(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)V

  private void configureFlightPlan(int, int, int);
    descriptor: (III)V

  private void registerTracking();
    descriptor: ()V

  private void tickCruise();
    descriptor: ()V

  private void spawnLegacyCruiseExhaust(double, double, double);
    descriptor: (DDD)V

  private void tickBallistic();
    descriptor: ()V

  private void tickTelBallistic();
    descriptor: ()V

  private void spawnLegacyBallisticExhaust(int);
    descriptor: (I)V

  private void tickGlide();
    descriptor: ()V

  private void updateLegacyVelocity(int);
    descriptor: (I)V

  private void applyLegacyHorizontalAcceleration();
    descriptor: ()V

  private double[] legacyHorizontalVector();
    descriptor: ()[D

  private void tickGeran();
    descriptor: ()V

  public boolean beginRemoteControl(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void handleRemoteInput(net.minecraft.entity.player.EntityPlayer, float, float, float, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;FFFI)V

  public boolean isRemoteControlled();
    descriptor: ()Z

  public float getRemoteThrottle();
    descriptor: ()F

  public double getGeranSpeedFactor();
    descriptor: ()D

  public float getGeranWarheadStrength();
    descriptor: ()F

  public boolean isGeranJetRunning();
    descriptor: ()Z

  public int getRemoteVehicleType();
    descriptor: ()I

  public int getDistanceFromLaunch();
    descriptor: ()I

  public int getRemoteControlRange();
    descriptor: ()I

  public int getMissileHealthPercent();
    descriptor: ()I

  private void tickGeranRemoteControl();
    descriptor: ()V

  private void endRemoteControl(java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Z)V

  private net.minecraft.entity.player.EntityPlayer findRemoteController();
    descriptor: ()Lnet/minecraft/entity/player/EntityPlayer;

  private net.minecraft.entity.player.EntityPlayer findPlayer(java.lang.String);
    descriptor: (Ljava/lang/String;)Lnet/minecraft/entity/player/EntityPlayer;

  private void beginRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void maintainRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void teleportRemotePresence(net.minecraft.entity.player.EntityPlayerMP);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;)V

  private void restoreRemotePresence(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void tickRemoteRestore();
    descriptor: ()V

  private void forceRestoreLocation(net.minecraft.entity.player.EntityPlayerMP, boolean);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Z)V

  private void sendRemoteTelemetry();
    descriptor: ()V

  private static void tell(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  private void updateGeranFlightPlan(double, double, double, int);
    descriptor: (DDDI)V

  private boolean isGeranDescentPathClear(double, double, double);
    descriptor: (DDD)Z

  private net.minecraft.entity.Entity findEntityContact(double, double, double);
    descriptor: (DDD)Lnet/minecraft/entity/Entity;

  private boolean isValidGeranImpactEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void logGeranImpact(boolean, net.minecraft.entity.Entity);
    descriptor: (ZLnet/minecraft/entity/Entity;)V

  private boolean isRemoteControllerEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void updateGeranRotation();
    descriptor: ()V

  public void configureAirLaunch(float, double, double, double);
    descriptor: (FDDD)V

  public boolean isAirLaunched();
    descriptor: ()Z

  private void tickAirLaunchedKh555();
    descriptor: ()V

  private double[] calculateKh555RouteAim(double, double, double);
    descriptor: (DDD)[D

  private static double kh555DesiredY(double, int, int);
    descriptor: (DII)D

  private static double kh555Speed(int, double);
    descriptor: (ID)D

  private static boolean kh555ShouldDetonate(double, double, double);
    descriptor: (DDD)Z

  private static double kh555DescentLimit(double, double);
    descriptor: (DD)D

  private void updateKh555Rotation();
    descriptor: ()V

  private void initializeAntiRadiationRoute();
    descriptor: ()V

  private void tickAntiRadiation();
    descriptor: ()V

  private void updateEmitterGuidance();
    descriptor: ()V

  private void applyAntiRadiationGuidance();
    descriptor: ()V

  private void destroyElectronicTargets();
    descriptor: ()V

  private void destroyElectronicTargetIfClose(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)V

  private void tickNuclearInterceptor();
    descriptor: ()V

  private net.minecraft.entity.Entity findNearestMissile(double);
    descriptor: (D)Lnet/minecraft/entity/Entity;

  private void tickAsat();
    descriptor: ()V

  private int loadedHeight(int, int);
    descriptor: (II)I

  private void removeSatellite();
    descriptor: ()V

  public void setSatelliteId(int);
    descriptor: (I)V

  private void detonatePayload();
    descriptor: ()V

  private void detonatePayloadScoped();
    descriptor: ()V

  private void igniteGeranImpactArea();
    descriptor: ()V

  private boolean isImpactBlock();
    descriptor: ()Z

  private boolean moveToWithImpact(double, double, double);
    descriptor: (DDD)Z

  private boolean isSolidBlockHit(net.minecraft.util.math.RayTraceResult);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;)Z

  private double impactDistanceSq(net.minecraft.util.math.RayTraceResult, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/Vec3d;)D

  private boolean isSolidImpactBlock(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)Z

  private void updateLegacyRotation();
    descriptor: ()V

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  public boolean beginCombatCrash();
    descriptor: ()Z

  protected int flightLifetime();
    descriptor: ()I

  protected void onLifetimeExpired();
    descriptor: ()V

  private void tickCombatCrash();
    descriptor: ()V

  private void finishCombatCrash(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private java.util.List<net.minecraft.item.ItemStack> getLegacyDebris();
    descriptor: ()Ljava/util/List;

  private net.minecraft.item.ItemStack getLegacyRareDrop();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  private java.util.List<net.minecraft.item.ItemStack> cruiseDebris(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Ljava/util/List;

  private java.util.List<net.minecraft.item.ItemStack> nationalCruiseDebris();
    descriptor: ()Ljava/util/List;

  private java.util.List<net.minecraft.item.ItemStack> ballisticDebris();
    descriptor: ()Ljava/util/List;

  public void setTrackedEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getTrackedEntityId();
    descriptor: ()I

  public void func_70106_y();
    descriptor: ()V

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private static com.wartec.wartecmod.port.content.MissileProfile legacyProfile(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)Lcom/wartec/wartecmod/port/content/MissileProfile;

  private static double square(double);
    descriptor: (D)D

  private static double blend(double, double, double);
    descriptor: (DDD)D

  private static float normalizeAngle(float);
    descriptor: (F)F

  private static double smoothStep(double);
    descriptor: (D)D

  private static double clamp(double, double, double);
    descriptor: (DDD)D

  private void normalizeMotion(double);
    descriptor: (D)V

  private double motionLength();
    descriptor: ()D

  private double randomSigned(double, double);
    descriptor: (DD)D

  private boolean lambda$tickCombatCrash$1(java.lang.Integer, java.lang.Integer);
    descriptor: (Ljava/lang/Integer;Ljava/lang/Integer;)Z

  private boolean lambda$moveToWithImpact$0(java.lang.Integer, java.lang.Integer);
    descriptor: (Ljava/lang/Integer;Ljava/lang/Integer;)Z

  static {};
    descriptor: ()V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AirToAirMissile extends com.wartec.wartecmod.port.entity.EntityWarTechOrdnance {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AirToAirMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier1Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier1Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier2Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier2Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier3Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiAirTier3Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiBallisticNuclearMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiBallisticNuclearMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiRadiationMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AntiRadiationMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$AsatMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$AsatMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Cj10Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Cj10Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CommandTruck extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CommandTruck(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileBuster extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileBuster(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileCluster extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileCluster(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileEmp extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileEmp(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileFragmentation extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileFragmentation(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileHe extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileHe(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileHydrogen extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileHydrogen(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileNuclear extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileNuclear(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileThermobaric extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$CruiseMissileThermobaric(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$ElectronicWarfareUnit extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$ElectronicWarfareUnit(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
abstract class com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedAircraft extends com.wartec.wartecmod.port.entity.EntityWarTechAircraft {
  com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedAircraft(net.minecraft.world.World, com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V
}
Compiled from "LegacyEntityTypes.java"
abstract class com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle extends com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle {
  com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle(net.minecraft.world.World, com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V
}
Compiled from "LegacyEntityTypes.java"
abstract class com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile extends com.wartec.wartecmod.port.entity.EntityWarTechMissile {
  com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile(net.minecraft.world.World, com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/content/MissileProfile;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericAircraft extends com.wartec.wartecmod.port.entity.EntityWarTechAircraft {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericAircraft(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericGroundVehicle extends com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericGroundVehicle(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericMissile extends com.wartec.wartecmod.port.entity.EntityWarTechMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericOrdnance extends com.wartec.wartecmod.port.entity.EntityWarTechOrdnance {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericOrdnance(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericSatelliteMissile extends com.wartec.wartecmod.port.entity.EntitySatelliteMissileNuclear {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GenericSatelliteMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Geran5Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Geran5Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$GeranMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$GeranMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$HypersonicMissileHe extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$HypersonicMissileHe(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$HypersonicMissileNuclear extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$HypersonicMissileNuclear(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$IskanderMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$IskanderMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$KalibrMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$KalibrMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Kh555Missile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Kh555Missile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$KineticRod extends com.wartec.wartecmod.port.entity.EntityWarTechOrdnance {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$KineticRod(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$LrhwMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$LrhwMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$MicroGasMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$MicroGasMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$MicroNeutronMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$MicroNeutronMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileAirDefense extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileAirDefense(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileArtillery extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$MobileArtillery(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Drone extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedAircraft {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Drone(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Munition extends com.wartec.wartecmod.port.entity.EntityWarTechOrdnance {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Mq9Munition(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$RadarTruck extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$RadarTruck(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$S400Radar extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedGroundVehicle {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$S400Radar(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$SlbmMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$SlbmMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$StormShadowMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$StormShadowMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$StrategicBomb extends com.wartec.wartecmod.port.entity.EntityWarTechOrdnance {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$StrategicBomb(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$SupersonicMissileHe extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$SupersonicMissileHe(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$SupersonicMissileHydrogen extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$SupersonicMissileHydrogen(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$TacticalAircraft extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedAircraft {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$TacticalAircraft(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$TomahawkMissile extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedMissile {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$TomahawkMissile(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes$Tu95Bomber extends com.wartec.wartecmod.port.entity.LegacyEntityTypes$FixedAircraft {
  public com.wartec.wartecmod.port.entity.LegacyEntityTypes$Tu95Bomber(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V
}
Compiled from "LegacyEntityTypes.java"
public final class com.wartec.wartecmod.port.entity.LegacyEntityTypes {
  private com.wartec.wartecmod.port.entity.LegacyEntityTypes();
    descriptor: ()V
}
Compiled from "ModernVehicleProfile.java"
public final class com.wartec.wartecmod.port.entity.ModernVehicleProfile extends java.lang.Enum<com.wartec.wartecmod.port.entity.ModernVehicleProfile> {
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile GRAD;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile HIMARS;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile URAGAN;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile SMERCH;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile BUK_M3;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile OSA;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile RADAR_9S18;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public final com.wartec.wartecmod.port.entity.WarTechEntityProfile entity;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public final java.lang.String model;
    descriptor: Ljava/lang/String;
  public final int slots;
    descriptor: I
  public final int tier;
    descriptor: I
  public final int prepareTicks;
    descriptor: I
  public final int interval;
    descriptor: I
  public final int reloadTicks;
    descriptor: I
  public final float scale;
    descriptor: F
  private static final com.wartec.wartecmod.port.entity.ModernVehicleProfile[] $VALUES;
    descriptor: [Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile[] values();
    descriptor: ()[Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  private com.wartec.wartecmod.port.entity.ModernVehicleProfile(com.wartec.wartecmod.port.entity.WarTechEntityProfile, java.lang.String, int, int, float, int, int, int);
    descriptor: (Ljava/lang/String;ILcom/wartec/wartecmod/port/entity/WarTechEntityProfile;Ljava/lang/String;IIFIII)V

  public boolean isMlrs();
    descriptor: ()Z

  public boolean isRadar();
    descriptor: ()Z

  public net.minecraft.item.Item ammunition();
    descriptor: ()Lnet/minecraft/item/Item;

  public net.minecraft.item.Item deploymentItem();
    descriptor: ()Lnet/minecraft/item/Item;

  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile of(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  static {};
    descriptor: ()V
}
Compiled from "WarTechEntityProfile.java"
public final class com.wartec.wartecmod.port.entity.WarTechEntityProfile extends java.lang.Enum<com.wartec.wartecmod.port.entity.WarTechEntityProfile> {
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile STORM_SHADOW;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile KH_555;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile AGM_88_HARM;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile GERAN_2;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MQ_9_REAPER;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile F_16C;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile SU_27;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile TU_95;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile KINETIC_ROD;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile FAB_5000;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile KAB_3000;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile COMMAND_TRUCK;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile RADAR_TRUCK;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MOBILE_AIR_DEFENSE;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MOBILE_ARTILLERY;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile ELECTRONIC_WARFARE;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile S400_RADAR;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile STRATEGIC_TOPOL_M;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile STRATEGIC_YARS;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile STRATEGIC_ORESHNIK;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile STRATEGIC_FLIGHT;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile TACTICAL_ISKANDER;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_GRAD;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_HIMARS;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_URAGAN;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_SMERCH;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_BUK_M3;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_OSA;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile MODERN_RADAR_9S18;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile ARTILLERY_D30;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static final com.wartec.wartecmod.port.entity.WarTechEntityProfile ARTILLERY_CAESAR;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  private final com.wartec.wartecmod.port.entity.WarTechEntityType type;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityType;
  private final double speed;
    descriptor: D
  private final double acceleration;
    descriptor: D
  private final double turnRate;
    descriptor: D
  private final double gravity;
    descriptor: D
  private final float explosionStrength;
    descriptor: F
  private final int maxLifetime;
    descriptor: I
  private final float width;
    descriptor: F
  private final float height;
    descriptor: F
  private final float maxHealth;
    descriptor: F
  private final com.hbm.api.entity.IRadarDetectable$RadarTargetType radarTargetType;
    descriptor: Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;
  private static final com.wartec.wartecmod.port.entity.WarTechEntityProfile[] $VALUES;
    descriptor: [Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public static com.wartec.wartecmod.port.entity.WarTechEntityProfile[] values();
    descriptor: ()[Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;

  public static com.wartec.wartecmod.port.entity.WarTechEntityProfile valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;

  private com.wartec.wartecmod.port.entity.WarTechEntityProfile(com.wartec.wartecmod.port.entity.WarTechEntityType, double, double, double, double, float, int, float, float, float, com.hbm.api.entity.IRadarDetectable$RadarTargetType);
    descriptor: (Ljava/lang/String;ILcom/wartec/wartecmod/port/entity/WarTechEntityType;DDDDFIFFFLcom/hbm/api/entity/IRadarDetectable$RadarTargetType;)V

  public com.wartec.wartecmod.port.entity.WarTechEntityType getType();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/WarTechEntityType;

  public double getSpeed();
    descriptor: ()D

  public double getAcceleration();
    descriptor: ()D

  public double getTurnRate();
    descriptor: ()D

  public double getGravity();
    descriptor: ()D

  public float getExplosionStrength();
    descriptor: ()F

  public int getMaxLifetime();
    descriptor: ()I

  public float getWidth();
    descriptor: ()F

  public float getHeight();
    descriptor: ()F

  public float getMaxHealth();
    descriptor: ()F

  public com.hbm.api.entity.IRadarDetectable$RadarTargetType getRadarTargetType();
    descriptor: ()Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;

  public static com.wartec.wartecmod.port.entity.WarTechEntityProfile byOrdinal(int, com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (ILcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;

  static {};
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$1 {
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$AirRaidRelay extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$AirRaidRelay();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$BallisticLauncher extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$BallisticLauncher();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$CommunicationRelay extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$CommunicationRelay();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoCruiseMissile extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoCruiseMissile();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagCh extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagCh();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagEu extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagEu();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagSu extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagSu();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagUs extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$DecoFlagUs();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$GeranLauncher extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$GeranLauncher();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
abstract class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeMachine extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  private com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeMachine();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D

  com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeMachine(com.wartec.wartecmod.port.gameplay.LegacyTileTypes$1);
    descriptor: (Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$1;)V
}
Compiled from "LegacyTileTypes.java"
abstract class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechVisual {
  private com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D

  com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeVisual(com.wartec.wartecmod.port.gameplay.LegacyTileTypes$1);
    descriptor: (Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$1;)V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$MobileGreg extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$MobileGreg();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$MobileHenry extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$MobileHenry();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$PatriotLauncher extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$PatriotLauncher();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$S400Launcher extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$S400Launcher();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$StrategicRadar extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$StrategicRadar();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration {
  private final java.lang.String legacyName;
    descriptor: Ljava/lang/String;
  private final java.lang.String registryPath;
    descriptor: Ljava/lang/String;
  private final java.lang.Class<? extends net.minecraft.tileentity.TileEntity> tileClass;
    descriptor: Ljava/lang/Class;
  private com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration(java.lang.String, java.lang.Class<? extends net.minecraft.tileentity.TileEntity>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)V

  public java.lang.String getLegacyName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getRegistryPath();
    descriptor: ()Ljava/lang/String;

  public java.lang.Class<? extends net.minecraft.tileentity.TileEntity> getTileClass();
    descriptor: ()Ljava/lang/Class;

  com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration(java.lang.String, java.lang.Class, com.wartec.wartecmod.port.gameplay.LegacyTileTypes$1);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$1;)V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$VlsExhaust extends com.wartec.wartecmod.tileentity.vls.TileEntityVlsExhaust {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$VlsExhaust();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$VlsLaunchTube extends com.wartec.wartecmod.port.gameplay.LegacyTileTypes$LongRangeMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$VlsLaunchTube();
    descriptor: ()V

  public double func_145833_n();
    descriptor: ()D
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes {
  private static final java.lang.String MODID;
    descriptor: Ljava/lang/String;
  private static final java.util.List<com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration> LEGACY_REGISTRATIONS;
    descriptor: Ljava/util/List;
  private com.wartec.wartecmod.port.gameplay.LegacyTileTypes();
    descriptor: ()V

  public static void registerAll();
    descriptor: ()V

  public static java.util.List<com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration> getLegacyRegistrations();
    descriptor: ()Ljava/util/List;

  public static com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine createMachine(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;

  public static com.wartec.wartecmod.port.gameplay.TileEntityWarTechVisual createVisual(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechVisual;

  private static java.lang.String normalize(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration machine(java.lang.String, java.lang.Class<? extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$TileRegistration;

  private static com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration visual(java.lang.String, java.lang.Class<? extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechVisual>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$TileRegistration;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityWarTechMachine.java"
public class com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine extends com.wartec.wartecmod.port.integration.PoweredAirDefenseTileEntity implements net.minecraft.inventory.IInventory {
  private final net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> inventory;
    descriptor: Lnet/minecraft/util/NonNullList;
  private boolean crewBlocked;
    descriptor: Z
  private boolean relayEnabled;
    descriptor: Z
  private boolean relayOnline;
    descriptor: Z
  private int linkedRelays;
    descriptor: I
  private int networkLaunchCooldown;
    descriptor: I
  private int openingAnimation;
    descriptor: I
  private boolean open;
    descriptor: Z
  private int shoot;
    descriptor: I
  private int pendingTargetEntityId;
    descriptor: I
  private boolean structureFormed;
    descriptor: Z
  private int warmup;
    descriptor: I
  private boolean alarmActive;
    descriptor: Z
  private int clientRadarContacts;
    descriptor: I
  private final int[] radarBlips;
    descriptor: [I
  private long manualGeranRequest;
    descriptor: J
  private boolean manualGeranPending;
    descriptor: Z
  private boolean samAutoFire;
    descriptor: Z
  private int clientSamRadars;
    descriptor: I
  private boolean samEnabled;
    descriptor: Z
  private boolean samClientInitialized;
    descriptor: Z
  private int samDeployment;
    descriptor: I
  private int samChannel;
    descriptor: I
  private int samNextChannel;
    descriptor: I
  private int samCap;
    descriptor: I
  private int samHold;
    descriptor: I
  private int samShownChannel;
    descriptor: I
  private float samYaw;
    descriptor: F
  private float samShownDeployment;
    descriptor: F
  private float samPreviousDeployment;
    descriptor: F
  private float samShownYaw;
    descriptor: F
  private float samPreviousYaw;
    descriptor: F
  private float samShownCap;
    descriptor: F
  private float samPreviousCap;
    descriptor: F
  public com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine();
    descriptor: ()V

  public boolean isCrewBlocked();
    descriptor: ()Z

  public boolean isSamAutoFire();
    descriptor: ()Z

  public int getSamNetworkRadars();
    descriptor: ()I

  public void setClientSamNetwork(int, boolean);
    descriptor: (IZ)V

  public int getSamAmmoCount();
    descriptor: ()I

  public int getCommandRadarId();
    descriptor: ()I

  public int getCommandDefenseTier();
    descriptor: ()I

  public long getCommandLaunchPower(boolean);
    descriptor: (Z)J

  public int getCommandRadarRange();
    descriptor: ()I

  public net.minecraft.nbt.NBTTagCompound commandDefenseTelemetry();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public static boolean isSamAmmo(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  public boolean isAnimatedSam();
    descriptor: ()Z

  private boolean isPatriotSam();
    descriptor: ()Z

  public boolean isSamEnabled();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public int getSamChannel();
    descriptor: ()I

  public void setClientSamState(boolean, int);
    descriptor: (ZI)V

  public float getSamDeployment(float);
    descriptor: (F)F

  public float getSamYaw(float);
    descriptor: (F)F

  public float getSamCap(float);
    descriptor: (F)F

  private void tickSamClient();
    descriptor: ()V

  public boolean isRemoteDefenseNode();
    descriptor: ()Z

  public void onLoad();
    descriptor: ()V

  public void func_73660_a();
    descriptor: ()V

  public long getMaxPower();
    descriptor: ()J

  protected double getRadarHorizontalRange();
    descriptor: ()D

  protected double getRadarVerticalRange();
    descriptor: ()D

  protected long getRadarEnergyUsePerTick();
    descriptor: ()J

  protected boolean updateRadarPowerAndGate();
    descriptor: ()Z

  protected int getRadarScanIntervalTicks();
    descriptor: ()I

  protected double getRadarSensorOffset();
    descriptor: ()D

  protected long getEngagementEnergyCost();
    descriptor: ()J

  protected int getEngagementCooldownTicks();
    descriptor: ()I

  protected boolean engageTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  protected void afterRadarTick();
    descriptor: ()V

  private void tickNetworkLauncher();
    descriptor: ()V

  private void tickSam();
    descriptor: ()V

  private void tickOpeningCycle();
    descriptor: ()V

  public void requestLaunch();
    descriptor: ()V

  private int loadedInterceptorTier();
    descriptor: ()I

  private int interceptorTierForTarget(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private int loadedInterceptorSlot(int);
    descriptor: (I)I

  private int radarId();
    descriptor: ()I

  private long launcherKey();
    descriptor: ()J

  protected boolean isValidRadarTarget(net.minecraft.entity.Entity, com.hbm.api.entity.IRadarDetectable$RadarTargetType);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;)Z

  private boolean isLauncher();
    descriptor: ()Z

  private boolean isRadarMachine();
    descriptor: ()Z

  public java.lang.String getLegacyMachineName();
    descriptor: ()Ljava/lang/String;

  public boolean isCommunicationRelay();
    descriptor: ()Z

  public boolean isStrategicRadar();
    descriptor: ()Z

  public boolean isVlsExhaust();
    descriptor: ()Z

  public boolean isBallisticLauncher();
    descriptor: ()Z

  public boolean isGeranLauncher();
    descriptor: ()Z

  public boolean isLaunchTube();
    descriptor: ()Z

  public boolean isAirRaidRelay();
    descriptor: ()Z

  private boolean hasOpeningCycle();
    descriptor: ()Z

  public int getLinkedRelays();
    descriptor: ()I

  public boolean isRelayEnabled();
    descriptor: ()Z

  public boolean isRelayOnline();
    descriptor: ()Z

  public boolean isAlarmActive();
    descriptor: ()Z

  public int getOpeningAnimation();
    descriptor: ()I

  public boolean isOpen();
    descriptor: ()Z

  public int getLaunchCountdown();
    descriptor: ()I

  public boolean isStructureFormed();
    descriptor: ()Z

  public void setStructureFormed(boolean);
    descriptor: (Z)V

  public int getWarmupPercent();
    descriptor: ()I

  public int getDisplayedRadarContacts();
    descriptor: ()I

  protected void onRadarContactsUpdated(java.util.List<com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact>);
    descriptor: (Ljava/util/List;)V

  public int getRadarBlipCount();
    descriptor: ()I

  public int getRadarBlip(int);
    descriptor: (I)I

  public void setClientRadarBlip(int, int);
    descriptor: (II)V

  public void setClientLegacyState(int, int, int, int, int, int, int, int, int, int, int, int);
    descriptor: (IIIIIIIIIIII)V

  public boolean handleLegacyGuiAction(int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean planningLaunch(com.wartec.wartecmod.port.planning.PlanningCommand, net.minecraft.util.math.BlockPos);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean launchLoadedMissile(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean launchFromDetonator(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean mayRemoteLaunch(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean launchFromDetonator(net.minecraft.entity.player.EntityPlayer, java.util.function.BooleanSupplier, java.util.function.Consumer<java.lang.Boolean>);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/util/function/BooleanSupplier;Ljava/util/function/Consumer;)Z

  public boolean launchAtCoordinates(int, int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (IILnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean launchLoadedMissile(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private boolean launchContractMissile(com.wartec.wartecmod.items.IMissileSpawningItem, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lcom/wartec/wartecmod/items/IMissileSpawningItem;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private net.minecraft.entity.Entity constructContractMissile(java.lang.Class<? extends net.minecraft.entity.Entity>, net.minecraft.util.math.BlockPos, com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine) throws java.lang.ReflectiveOperationException;
    descriptor: (Ljava/lang/Class;Lnet/minecraft/util/math/BlockPos;Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;)Lnet/minecraft/entity/Entity;

  private boolean isProfileAccepted(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)Z

  private boolean requiresDesignator(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)Z

  private long requiredLaunchPower(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)J

  private long consumedLaunchPower(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)J

  private void finishMissileLaunch(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)V

  private void finishMissileLaunch(com.wartec.wartecmod.port.content.MissileProfile, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;Z)V

  private com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine findConnectedVlsExhaust();
    descriptor: ()Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;

  private static long packXZ(int, int);
    descriptor: (II)J

  public boolean launchGeranRemote(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private java.lang.String manualGeranError(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Ljava/lang/String;

  private boolean geranTargetInRange(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)Z

  private static boolean isGeranAmmo(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  private boolean launchGeranRemote(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private static boolean tellGeranFailure(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z

  private void chargeFromBattery();
    descriptor: ()V

  private void updateAirRaidAlarm();
    descriptor: ()V

  public void shutdownStrategicRadar();
    descriptor: ()V

  private java.lang.String blockName();
    descriptor: ()Ljava/lang/String;

  public void func_145843_s();
    descriptor: ()V

  public void onChunkUnload();
    descriptor: ()V

  private void disconnectNetworkServices();
    descriptor: ()V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private void writeLegacyInventory(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private void readLegacyInventory(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_191420_l();
    descriptor: ()Z

  public net.minecraft.item.ItemStack func_70301_a(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70298_a(int, int);
    descriptor: (II)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70304_b(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public void func_70299_a(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)V

  private void syncInventoryState();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public boolean func_145818_k_();
    descriptor: ()Z

  public net.minecraft.util.text.ITextComponent func_145748_c_();
    descriptor: ()Lnet/minecraft/util/text/ITextComponent;

  public int func_70297_j_();
    descriptor: ()I

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_174889_b(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void func_174886_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public int func_174887_a_(int);
    descriptor: (I)I

  public void func_174885_b(int, int);
    descriptor: (II)V

  public int func_174890_g();
    descriptor: ()I

  public void func_174888_l();
    descriptor: ()V

  private void lambda$launchGeranRemote$7(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$launchGeranRemote$6(long, net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack, long);
    descriptor: (JLnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;J)Z

  private boolean lambda$launchFromDetonator$5(java.util.function.BooleanSupplier, net.minecraft.util.math.Vec3d[], net.minecraft.item.ItemStack, boolean[], java.util.function.Consumer);
    descriptor: (Ljava/util/function/BooleanSupplier;[Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/item/ItemStack;[ZLjava/util/function/Consumer;)Z

  private static void lambda$null$4(net.minecraft.util.math.Vec3d[], net.minecraft.util.math.Vec3d);
    descriptor: ([Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$launchFromDetonator$3(java.util.function.BooleanSupplier, net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack);
    descriptor: (Ljava/util/function/BooleanSupplier;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z

  private static void lambda$launchFromDetonator$2(java.lang.Boolean);
    descriptor: (Ljava/lang/Boolean;)V

  private static boolean lambda$launchFromDetonator$1();
    descriptor: ()Z

  private boolean lambda$tickNetworkLauncher$0(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z
}
Compiled from "EntityGarrisonNpc.java"
public final class com.wartec.wartecmod.port.garrison.EntityGarrisonNpc extends net.minecraft.entity.EntityCreature implements net.minecraft.inventory.IInventory,com.wartec.wartecmod.port.integration.ITeamOwned,net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData {
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> ROLE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> STATUS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> AIMING;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> AIM_YAW;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> AIM_PITCH;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> AIM_BODY;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> LOOK;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> TRANSPORT_SEAT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private com.wartec.wartecmod.port.garrison.SoldierProfile soldier;
    descriptor: Lcom/wartec/wartecmod/port/garrison/SoldierProfile;
  private final net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> stores;
    descriptor: Lnet/minecraft/util/NonNullList;
  public java.util.UUID owner;
    descriptor: Ljava/util/UUID;
  public java.util.UUID leader;
    descriptor: Ljava/util/UUID;
  public java.util.UUID serviceTarget;
    descriptor: Ljava/util/UUID;
  private java.lang.String team;
    descriptor: Ljava/lang/String;
  public java.lang.String group;
    descriptor: Ljava/lang/String;
  public com.wartec.wartecmod.port.garrison.GarrisonOrder order;
    descriptor: Lcom/wartec/wartecmod/port/garrison/GarrisonOrder;
  public com.wartec.wartecmod.port.garrison.GarrisonRole trainingRole;
    descriptor: Lcom/wartec/wartecmod/port/garrison/GarrisonRole;
  public com.wartec.wartecmod.port.garrison.GarrisonOrder trainingResume;
    descriptor: Lcom/wartec/wartecmod/port/garrison/GarrisonOrder;
  public int trainingProgress;
    descriptor: I
  public net.minecraft.util.math.BlockPos post;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos stock;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos rest;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos home;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos serviceBlock;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public final java.util.List<net.minecraft.util.math.BlockPos> route;
    descriptor: Ljava/util/List;
  public int policy;
    descriptor: I
  public int radius;
    descriptor: I
  public int routeIndex;
    descriptor: I
  public int experience;
    descriptor: I
  public int revision;
    descriptor: I
  public float sectorYaw;
    descriptor: F
  public boolean shifts;
    descriptor: Z
  public long nextMeal;
    descriptor: J
  public long suppressedUntil;
    descriptor: J
  private int workTicks;
    descriptor: I
  private int routeWait;
    descriptor: I
  private int shotCooldown;
    descriptor: I
  private int blockedTicks;
    descriptor: I
  private net.minecraft.util.math.BlockPos walkingTo;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private final com.wartec.wartecmod.port.garrison.InfantryNavigation navigation;
    descriptor: Lcom/wartec/wartecmod/port/garrison/InfantryNavigation;
  private net.minecraft.util.math.BlockPos trainingReturnPost;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private net.minecraft.util.math.BlockPos coverPoint;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private long coverSearchAt;
    descriptor: J
  private long lastSeenAt;
    descriptor: J
  private net.minecraft.util.math.BlockPos lastSeenPoint;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private final java.util.Map<java.util.UUID, java.lang.Integer> warnings;
    descriptor: Ljava/util/Map;
  public int transportSeat();
    descriptor: ()I

  public void transportSeat(int);
    descriptor: (I)V

  public com.wartec.wartecmod.port.garrison.SoldierProfile career();
    descriptor: ()Lcom/wartec/wartecmod/port/garrison/SoldierProfile;

  public int appearance();
    descriptor: ()I

  public void militaryStatus(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void militaryMove(net.minecraft.util.math.BlockPos, double);
    descriptor: (Lnet/minecraft/util/math/BlockPos;D)V

  public void militaryMovePrecise(net.minecraft.util.math.BlockPos, double);
    descriptor: (Lnet/minecraft/util/math/BlockPos;D)V

  public void militaryFollowPath(net.minecraft.util.math.BlockPos, net.minecraft.pathfinding.Path, double);
    descriptor: (Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/pathfinding/Path;D)V

  void militaryNavigationPath(net.minecraft.util.math.BlockPos, net.minecraft.pathfinding.Path, double);
    descriptor: (Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/pathfinding/Path;D)V

  public void militaryStop();
    descriptor: ()V

  public void nearMiss(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  public void serviceGain(int);
    descriptor: (I)V

  public void battleGain(net.minecraft.entity.EntityLivingBase, float);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;F)V

  public com.wartec.wartecmod.port.garrison.InfantryNavigation$Result militaryNavigate(net.minecraft.util.math.BlockPos, double, double, boolean);
    descriptor: (Lnet/minecraft/util/math/BlockPos;DDZ)Lcom/wartec/wartecmod/port/garrison/InfantryNavigation$Result;

  private net.minecraft.item.ItemStack cargo();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public com.wartec.wartecmod.port.garrison.EntityGarrisonNpc(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  protected void func_70088_a();
    descriptor: ()V

  protected void func_184651_r();
    descriptor: ()V

  protected void func_110147_ax();
    descriptor: ()V

  public void recruit(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)V

  public void recruitIdentity(java.util.UUID, java.lang.String, net.minecraft.util.math.BlockPos);
    descriptor: (Ljava/util/UUID;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)V

  public java.lang.String scope();
    descriptor: ()Ljava/lang/String;

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public java.lang.String getOwnerTeam();
    descriptor: ()Ljava/lang/String;

  public void setOwnerTeam(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public boolean militaryAssist();
    descriptor: ()Z

  public void militaryMedical();
    descriptor: ()V

  public boolean infantryReady();
    descriptor: ()Z

  public com.wartec.wartecmod.port.garrison.GarrisonRole role();
    descriptor: ()Lcom/wartec/wartecmod/port/garrison/GarrisonRole;

  public void role(com.wartec.wartecmod.port.garrison.GarrisonRole);
    descriptor: (Lcom/wartec/wartecmod/port/garrison/GarrisonRole;)V

  public java.lang.String status();
    descriptor: ()Ljava/lang/String;

  public boolean weaponAiming();
    descriptor: ()Z

  public float weaponYaw();
    descriptor: ()F

  public float weaponPitch();
    descriptor: ()F

  public void setWeaponAim(boolean);
    descriptor: (Z)V

  private static float turn(float, float, float);
    descriptor: (FFF)F

  public void turnWeaponToward(float, float);
    descriptor: (FF)V

  private void status(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  protected boolean func_70692_ba();
    descriptor: ()Z

  public boolean func_98052_bS();
    descriptor: ()Z

  public boolean func_70613_aW();
    descriptor: ()Z

  protected boolean func_184645_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  public void func_70636_d();
    descriptor: ()V

  private boolean consume(net.minecraft.item.Item);
    descriptor: (Lnet/minecraft/item/Item;)Z

  private boolean has(net.minecraft.item.Item);
    descriptor: (Lnet/minecraft/item/Item;)Z

  private void dutyTick();
    descriptor: ()V

  private static boolean protectedPlayer(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void scan();
    descriptor: ()V

  private void report(net.minecraft.entity.Entity, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/lang/String;)V

  private void combat(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  private net.minecraft.util.math.BlockPos findCover(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/util/math/BlockPos;

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  private boolean assist();
    descriptor: ()Z

  private void service();
    descriptor: ()V

  private void face(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private void warehouse();
    descriptor: ()V

  public void startTraining(com.wartec.wartecmod.port.garrison.GarrisonOrder);
    descriptor: (Lcom/wartec/wartecmod/port/garrison/GarrisonOrder;)V

  public void cancelCourse();
    descriptor: ()V

  private void boardVehicle();
    descriptor: ()V

  public float[] vehicleInputs(com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechGroundVehicle;)[F

  private boolean safeVehicleExit(com.wartec.wartecmod.port.entity.EntityWarTechGroundVehicle);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechGroundVehicle;)Z

  private void fetch(net.minecraft.item.Item, com.wartec.wartecmod.port.entity.EntityWarTechBase);
    descriptor: (Lnet/minecraft/item/Item;Lcom/wartec/wartecmod/port/entity/EntityWarTechBase;)V

  private void medical();
    descriptor: ()V

  private void walk(net.minecraft.util.math.BlockPos, double);
    descriptor: (Lnet/minecraft/util/math/BlockPos;D)V

  private void stop();
    descriptor: ()V

  private static float approach(float, float, float);
    descriptor: (FFF)F

  public void changed();
    descriptor: ()V

  public net.minecraft.nbt.NBTTagCompound summary();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void func_70645_a(net.minecraft.util.DamageSource);
    descriptor: (Lnet/minecraft/util/DamageSource;)V

  protected void func_82160_b(boolean, int);
    descriptor: (ZI)V

  protected void func_70628_a(boolean, int);
    descriptor: (ZI)V

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_191420_l();
    descriptor: ()Z

  public net.minecraft.item.ItemStack func_70301_a(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70298_a(int, int);
    descriptor: (II)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70304_b(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public void func_70299_a(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)V

  public int func_70297_j_();
    descriptor: ()I

  public void func_70296_d();
    descriptor: ()V

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_174889_b(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void func_174886_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public int func_174887_a_(int);
    descriptor: (I)I

  public void func_174885_b(int, int);
    descriptor: (II)V

  public int func_174890_g();
    descriptor: ()I

  public void func_174888_l();
    descriptor: ()V

  static {};
    descriptor: ()V
}
Compiled from "GarrisonAccess.java"
public final class com.wartec.wartecmod.port.garrison.GarrisonAccess {
  private com.wartec.wartecmod.port.garrison.GarrisonAccess();
    descriptor: ()V

  public static boolean friendly(com.wartec.wartecmod.port.garrison.EntityGarrisonNpc, net.minecraft.entity.Entity);
    descriptor: (Lcom/wartec/wartecmod/port/garrison/EntityGarrisonNpc;Lnet/minecraft/entity/Entity;)Z

  public static boolean mayOrder(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z

  public static boolean mayOrder(net.minecraft.entity.player.EntityPlayer, com.wartec.wartecmod.port.garrison.EntityGarrisonNpc);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/wartec/wartecmod/port/garrison/EntityGarrisonNpc;)Z

  public static boolean manage(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z

  public static void establish(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public static boolean admitted(com.wartec.wartecmod.port.garrison.EntityGarrisonNpc, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lcom/wartec/wartecmod/port/garrison/EntityGarrisonNpc;Lnet/minecraft/entity/player/EntityPlayer;)Z

  public static boolean ownsInventory(com.wartec.wartecmod.port.garrison.EntityGarrisonNpc, java.lang.Object);
    descriptor: (Lcom/wartec/wartecmod/port/garrison/EntityGarrisonNpc;Ljava/lang/Object;)Z
}
Compiled from "AirDefenseFireControl.java"
public final class com.wartec.wartecmod.port.integration.AirDefenseFireControl {
  private com.wartec.wartecmod.port.integration.AirDefenseFireControl();
    descriptor: ()V

  public static net.minecraft.util.math.Vec3d lead(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, int, int);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;II)Lnet/minecraft/util/math/Vec3d;

  public static double speed(int);
    descriptor: (I)D

  public static boolean canLaunch(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double, int, int);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;DII)Z

  public static net.minecraft.util.math.Vec3d forecast(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)Lnet/minecraft/util/math/Vec3d;

  public static double meetingTime(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d, double, double, int);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;DDI)D

  public static double meetingTime(java.util.function.IntFunction<net.minecraft.util.math.Vec3d>, int, double, double, int);
    descriptor: (Ljava/util/function/IntFunction;IDDI)D

  private static boolean finite(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)Z

  private static net.minecraft.util.math.Vec3d lambda$meetingTime$1(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d, int);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;I)Lnet/minecraft/util/math/Vec3d;

  private static net.minecraft.util.math.Vec3d lambda$canLaunch$0(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, int);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;I)Lnet/minecraft/util/math/Vec3d;
}
Compiled from "AirDefenseVisibility.java"
public final class com.wartec.wartecmod.port.integration.AirDefenseVisibility {
  public static final int MAX_CONTACT_CHECKS;
    descriptor: I
  private com.wartec.wartecmod.port.integration.AirDefenseVisibility();
    descriptor: ()V

  public static boolean clear(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d, com.wartec.wartecmod.port.integration.AirDefenseVisibility$Environment);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Lcom/wartec/wartecmod/port/integration/AirDefenseVisibility$Environment;)Z

  public static boolean clear(net.minecraft.world.World, net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Z

  public static boolean visible(net.minecraft.world.World, net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;)Z
}
Compiled from "PoweredAirDefenseTileEntity.java"
public abstract class com.wartec.wartecmod.port.integration.PoweredAirDefenseTileEntity extends com.wartec.wartecmod.port.integration.PoweredRadarTileEntity {
  private static final java.lang.String COOLDOWN_KEY;
    descriptor: Ljava/lang/String;
  private int engagementCooldown;
    descriptor: I
  private int currentTargetEntityId;
    descriptor: I
  public com.wartec.wartecmod.port.integration.PoweredAirDefenseTileEntity();
    descriptor: ()V

  protected void afterRadarTick();
    descriptor: ()V

  public final int getEngagementCooldown();
    descriptor: ()I

  public final int getCurrentTargetEntityId();
    descriptor: ()I

  protected long getEngagementEnergyCost();
    descriptor: ()J

  protected abstract int getEngagementCooldownTicks();
    descriptor: ()I

  protected abstract boolean engageTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  protected boolean canEngageTarget(com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact);
    descriptor: (Lcom/wartec/wartecmod/port/integration/HbmRadarScanner$RadarContact;)Z

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact selectTarget();
    descriptor: ()Lcom/wartec/wartecmod/port/integration/HbmRadarScanner$RadarContact;
}
Compiled from "PoweredRadarTileEntity.java"
public abstract class com.wartec.wartecmod.port.integration.PoweredRadarTileEntity extends com.wartec.wartecmod.port.integration.HbmPoweredTileEntity implements net.minecraft.util.ITickable {
  private static final java.lang.String RADAR_ENABLED_KEY;
    descriptor: Ljava/lang/String;
  private boolean radarEnabled;
    descriptor: Z
  private boolean radarOperational;
    descriptor: Z
  private int scanTicker;
    descriptor: I
  private java.util.List<com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact> contacts;
    descriptor: Ljava/util/List;
  public com.wartec.wartecmod.port.integration.PoweredRadarTileEntity();
    descriptor: ()V

  public void func_73660_a();
    descriptor: ()V

  public final boolean isRadarEnabled();
    descriptor: ()Z

  public final void setRadarEnabled(boolean);
    descriptor: (Z)V

  public final boolean isRadarOperational();
    descriptor: ()Z

  public final void setClientRadarOperational(boolean);
    descriptor: (Z)V

  public final java.util.List<com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact> getRadarContacts();
    descriptor: ()Ljava/util/List;

  protected abstract double getRadarHorizontalRange();
    descriptor: ()D

  protected abstract double getRadarVerticalRange();
    descriptor: ()D

  protected abstract long getRadarEnergyUsePerTick();
    descriptor: ()J

  protected boolean updateRadarPowerAndGate();
    descriptor: ()Z

  protected int getRadarScanIntervalTicks();
    descriptor: ()I

  protected int getRadarContactLimit();
    descriptor: ()I

  protected double getRadarSensorOffset();
    descriptor: ()D

  protected boolean excludeFriendlyContacts();
    descriptor: ()Z

  protected boolean isValidRadarTarget(net.minecraft.entity.Entity, com.hbm.api.entity.IRadarDetectable$RadarTargetType);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;)Z

  protected void onRadarContactsUpdated(java.util.List<com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact>);
    descriptor: (Ljava/util/List;)V

  protected void afterRadarTick();
    descriptor: ()V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private void clearContacts();
    descriptor: ()V
}
Compiled from "VlsInterceptorGuidance.java"
public final class com.wartec.wartecmod.port.integration.VlsInterceptorGuidance {
  private static final double[] SPEEDS;
    descriptor: [D
  private static final double[] MALFUNCTION_CHANCES;
    descriptor: [D
  private static final float[] MALFUNCTION_EXPLOSIONS;
    descriptor: [F
  private static final double[][] INTERCEPT_CHANCES;
    descriptor: [[D
  private static final java.util.Map<com.wartec.wartecmod.port.entity.EntityWarTechMissile, com.wartec.wartecmod.port.integration.VlsInterceptorGuidance$GuidanceState> GUIDANCE_STATES;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<com.wartec.wartecmod.port.entity.EntityWarTechMissile, com.wartec.wartecmod.port.integration.VlsInterceptorGuidance$AbortState> ABORT_STATES;
    descriptor: Ljava/util/Map;
  private com.wartec.wartecmod.port.integration.VlsInterceptorGuidance();
    descriptor: ()V

  public static boolean configureStationaryLaunch(com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;I)Z

  public static boolean configureMobileLaunch(com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity, int, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;IZ)Z

  public static void tick(com.wartec.wartecmod.port.entity.EntityWarTechMissile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;I)V

  public static void spawnClientTrail(com.wartec.wartecmod.port.entity.EntityWarTechMissile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;)V

  private static com.wartec.wartecmod.port.integration.VlsInterceptorGuidance$GuidanceState updateTargetMotion(com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity, long);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;J)Lcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance$GuidanceState;

  private static double solveInterceptTime(double, double, double, double, double, double, double);
    descriptor: (DDDDDDD)D

  private static void beginAbort(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int, int, com.wartec.wartecmod.port.integration.VlsInterceptorGuidance$GuidanceState);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;IILcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance$GuidanceState;)V

  private static void tickAbort(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int, com.wartec.wartecmod.port.integration.VlsInterceptorGuidance$AbortState);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;ILcom/wartec/wartecmod/port/integration/VlsInterceptorGuidance$AbortState;)V

  private static void tickMalfunction(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;I)V

  private static void smoothSamDeparture(com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.util.math.Vec3d);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/util/math/Vec3d;)V

  private static void intercept(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity, int, int);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;II)V

  private static void successfulIntercept(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;)V

  private static void failedIntercept(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/entity/Entity;I)V

  private static net.minecraft.util.math.Vec3d physicalImpact(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  private static net.minecraft.util.math.Vec3d incidentalImpact(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  private static double getInterceptChance(int, int, net.minecraft.entity.Entity);
    descriptor: (IILnet/minecraft/entity/Entity;)D

  private static double getInterceptorSpeed(int, int, net.minecraft.entity.Entity);
    descriptor: (IILnet/minecraft/entity/Entity;)D

  private static boolean isValidTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static int getTargetTier(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static void detonateAbort(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int, double, double, double);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;IDDD)V

  private static void detonateMalfunction(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int, double, double, double);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;IDDD)V

  private static void detonateGroundImpact(net.minecraft.world.World, com.wartec.wartecmod.port.entity.EntityWarTechMissile, int, int, double, double, double, boolean);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/entity/EntityWarTechMissile;IIDDDZ)V

  private static void spawnSuccessfulInterceptParticles(net.minecraft.world.World, double, double, double, boolean);
    descriptor: (Lnet/minecraft/world/World;DDDZ)V

  public static void spawnLaunchSmoke(net.minecraft.world.World, double, double, double, int);
    descriptor: (Lnet/minecraft/world/World;DDDI)V

  private static void updateRotation(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  static {};
    descriptor: ()V
}
```

### hbmJar

Archive `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\NTM-CE-1.12.2-2.6.1.0.jar`. SHA-256 `43B0A3F71E58CCA548D3FF1AA01FAF45AD2EAA5477ADFCAA9D161300B589266D`.
Command `javap -p -s -classpath "D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\NTM-CE-1.12.2-2.6.1.0.jar" <classes listed below>`.
```text
Compiled from "TurretArty.java"
public class com.hbm.blocks.turret.TurretArty extends com.hbm.blocks.BlockDummyable {
  public com.hbm.blocks.turret.TurretArty(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;

  public int[] getDimensions();
    descriptor: ()[I

  public int getOffset();
    descriptor: ()I

  public boolean func_180639_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z
}
Compiled from "TurretBaseNT.java"
public abstract class com.hbm.blocks.turret.TurretBaseNT extends com.hbm.blocks.BlockDummyable {
  public com.hbm.blocks.turret.TurretBaseNT(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public int[] getDimensions();
    descriptor: ()[I

  public int getOffset();
    descriptor: ()I

  public net.minecraft.util.math.AxisAlignedBB func_185496_a(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/AxisAlignedBB;

  public boolean func_180639_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z
}
Compiled from "TurretChekhov.java"
public class com.hbm.blocks.turret.TurretChekhov extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretChekhov(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretFriendly.java"
public class com.hbm.blocks.turret.TurretFriendly extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretFriendly(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretFritz.java"
public class com.hbm.blocks.turret.TurretFritz extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretFritz(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretHIMARS.java"
public class com.hbm.blocks.turret.TurretHIMARS extends com.hbm.blocks.BlockDummyable {
  public com.hbm.blocks.turret.TurretHIMARS(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;

  public int[] getDimensions();
    descriptor: ()[I

  public int getOffset();
    descriptor: ()I

  public boolean func_180639_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z
}
Compiled from "TurretHoward.java"
public class com.hbm.blocks.turret.TurretHoward extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretHoward(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretHowardDamaged.java"
public class com.hbm.blocks.turret.TurretHowardDamaged extends com.hbm.blocks.BlockDummyable {
  public com.hbm.blocks.turret.TurretHowardDamaged(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;

  public int[] getDimensions();
    descriptor: ()[I

  public int getOffset();
    descriptor: ()I

  public net.minecraft.util.math.AxisAlignedBB func_185496_a(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/AxisAlignedBB;
}
Compiled from "TurretJeremy.java"
public class com.hbm.blocks.turret.TurretJeremy extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretJeremy(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretMaxwell.java"
public class com.hbm.blocks.turret.TurretMaxwell extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretMaxwell(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretRichard.java"
public class com.hbm.blocks.turret.TurretRichard extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretRichard(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "TurretSentry.java"
public class com.hbm.blocks.turret.TurretSentry extends com.hbm.lib.NTMBlockContainer {
  java.util.Random rand;
    descriptor: Ljava/util/Random;
  public com.hbm.blocks.turret.TurretSentry(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;

  public boolean func_180639_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z

  public net.minecraft.util.EnumBlockRenderType func_149645_b(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/util/EnumBlockRenderType;

  public boolean func_149662_c(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public void func_180663_b(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V
}
Compiled from "TurretSentryDamaged.java"
public class com.hbm.blocks.turret.TurretSentryDamaged extends net.minecraft.block.BlockContainer {
  public com.hbm.blocks.turret.TurretSentryDamaged(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;

  public int getOffset();
    descriptor: ()I

  public net.minecraft.util.EnumBlockRenderType func_149645_b(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/util/EnumBlockRenderType;

  public boolean func_149662_c(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public net.minecraft.item.Item func_180660_a(net.minecraft.block.state.IBlockState, java.util.Random, int);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;I)Lnet/minecraft/item/Item;
}
Compiled from "TurretTauon.java"
public class com.hbm.blocks.turret.TurretTauon extends com.hbm.blocks.turret.TurretBaseNT {
  public com.hbm.blocks.turret.TurretTauon(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public net.minecraft.tileentity.TileEntity func_149915_a(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/tileentity/TileEntity;
}
Compiled from "IControlReceiver.java"
public interface com.hbm.interfaces.IControlReceiver {
  public abstract boolean hasPermission(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public abstract void receiveControl(net.minecraft.entity.player.EntityPlayerMP, net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/nbt/NBTTagCompound;)V
}
Compiled from "ContainerTurretBase.java"
public class com.hbm.inventory.container.ContainerTurretBase extends net.minecraft.inventory.Container {
  private final com.hbm.tileentity.turret.TileEntityTurretBaseNT turret;
    descriptor: Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;
  private static final com.hbm.inventory.TransferStrategy TRANSFER_STRATEGY;
    descriptor: Lcom/hbm/inventory/TransferStrategy;
  public com.hbm.inventory.container.ContainerTurretBase(net.minecraft.entity.player.InventoryPlayer, com.hbm.tileentity.turret.TileEntityTurretBaseNT);
    descriptor: (Lnet/minecraft/entity/player/InventoryPlayer;Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;)V

  private static boolean isBiometry(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  private static boolean isGeneralInventoryItem(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  public net.minecraft.item.ItemStack func_82846_b(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Lnet/minecraft/item/ItemStack;

  public boolean func_75145_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  static {};
    descriptor: ()V
}
Compiled from "NBTControlPacket.java"
public class com.hbm.packet.toserver.NBTControlPacket$Handler implements net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler<com.hbm.packet.toserver.NBTControlPacket, net.minecraftforge.fml.common.network.simpleimpl.IMessage> {
  public com.hbm.packet.toserver.NBTControlPacket$Handler();
    descriptor: ()V

  public net.minecraftforge.fml.common.network.simpleimpl.IMessage onMessage(com.hbm.packet.toserver.NBTControlPacket, net.minecraftforge.fml.common.network.simpleimpl.MessageContext);
    descriptor: (Lcom/hbm/packet/toserver/NBTControlPacket;Lnet/minecraftforge/fml/common/network/simpleimpl/MessageContext;)Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;

  public net.minecraftforge.fml.common.network.simpleimpl.IMessage onMessage(net.minecraftforge.fml.common.network.simpleimpl.IMessage, net.minecraftforge.fml.common.network.simpleimpl.MessageContext);
    descriptor: (Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;Lnet/minecraftforge/fml/common/network/simpleimpl/MessageContext;)Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;

  private static void lambda$onMessage$0(net.minecraftforge.fml.common.network.simpleimpl.MessageContext, com.hbm.packet.toserver.NBTControlPacket);
    descriptor: (Lnet/minecraftforge/fml/common/network/simpleimpl/MessageContext;Lcom/hbm/packet/toserver/NBTControlPacket;)V
}
Compiled from "NBTControlPacket.java"
public class com.hbm.packet.toserver.NBTControlPacket extends com.hbm.packet.threading.PrecompiledPacket {
  private int x;
    descriptor: I
  private int y;
    descriptor: I
  private int z;
    descriptor: I
  private net.minecraft.nbt.NBTTagCompound nbt;
    descriptor: Lnet/minecraft/nbt/NBTTagCompound;
  private io.netty.buffer.ByteBuf payload;
    descriptor: Lio/netty/buffer/ByteBuf;
  public com.hbm.packet.toserver.NBTControlPacket();
    descriptor: ()V

  public com.hbm.packet.toserver.NBTControlPacket(net.minecraft.nbt.NBTTagCompound, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;Lnet/minecraft/util/math/BlockPos;)V

  public com.hbm.packet.toserver.NBTControlPacket(net.minecraft.nbt.NBTTagCompound, int, int, int);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;III)V

  public void toBytes(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void fromBytes(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public io.netty.buffer.ByteBuf jvmdowngrader$nest$com_hbm_packet_toserver_NBTControlPacket$get$payload();
    descriptor: ()Lio/netty/buffer/ByteBuf;

  public void jvmdowngrader$nest$com_hbm_packet_toserver_NBTControlPacket$set$payload(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V
}
Compiled from "TileEntityTurretArty.java"
public class com.hbm.tileentity.turret.TileEntityTurretArty extends com.hbm.tileentity.turret.TileEntityTurretBaseArtillery implements com.hbm.tileentity.IGUIProvider {
  public static final short MODE_ARTILLERY;
    descriptor: S
  public static final short MODE_CANNON;
    descriptor: S
  public static final short MODE_MANUAL;
    descriptor: S
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  public short mode;
    descriptor: S
  public double barrelPos;
    descriptor: D
  public double lastBarrelPos;
    descriptor: D
  int timer;
    descriptor: I
  private boolean didJustShoot;
    descriptor: Z
  private boolean retracting;
    descriptor: Z
  static final boolean $assertionsDisabled;
    descriptor: Z
  public com.hbm.tileentity.turret.TileEntityTurretArty();
    descriptor: ()V

  public java.util.List<net.minecraft.item.ItemStack> getAmmoTypesForDisplay();
    descriptor: ()Ljava/util/List;

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public long getMaxPower();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public double getHeightOffset();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public int getDecetorInterval();
    descriptor: ()I

  public boolean doLOSCheck();
    descriptor: ()Z

  protected void alignTurret();
    descriptor: ()V

  public double getV0();
    descriptor: ()D

  public net.minecraft.item.ItemStack getShellLoaded();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public void consumeAmmo(net.minecraft.item.Item);
    descriptor: (Lnet/minecraft/item/Item;)V

  public void spawnShell(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public int casingDelay();
    descriptor: ()I

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public void handleButtonPacket(int, int);
    descriptor: (II)V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  protected void spawnCasing();
    descriptor: ()V

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  public java.lang.Object[] addCoords(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.String[] methods();
    descriptor: ()[Ljava/lang/String;

  public java.lang.Object[] invoke(java.lang.String, li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments) throws java.lang.Exception;
    descriptor: (Ljava/lang/String;Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  static {};
    descriptor: ()V

  private static java.lang.String jvmdowngrader$concat$alignTurret$1(java.lang.String, java.lang.String, java.lang.String, java.lang.String, double, double);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;DD)Ljava/lang/String;
}
Compiled from "TileEntityTurretBaseArtillery.java"
public abstract class com.hbm.tileentity.turret.TileEntityTurretBaseArtillery extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IRadarCommandReceiver {
  protected java.util.List<net.minecraft.util.math.Vec3d> targetQueue;
    descriptor: Ljava/util/List;
  public com.hbm.tileentity.turret.TileEntityTurretBaseArtillery();
    descriptor: ()V

  public boolean sendCommandPosition(int, int, int);
    descriptor: (III)Z

  public boolean sendCommandEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public net.minecraft.util.math.Vec3d getEntityPos(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  public void enqueueTarget(double, double, double);
    descriptor: (DDD)V

  public abstract boolean doLOSCheck();
    descriptor: ()Z

  public boolean entityInLOS(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  protected void updateConnections();
    descriptor: ()V

  public java.lang.String getComponentName();
    descriptor: ()Ljava/lang/String;

  public java.lang.Object[] getCurrentTarget(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] getTargetDistance(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.String[] getFunctionInfo();
    descriptor: ()[Ljava/lang/String;

  public java.lang.String runRORFunction(java.lang.String, java.lang.String[]);
    descriptor: (Ljava/lang/String;[Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "TileEntityTurretBaseNT.java"
class com.hbm.tileentity.turret.TileEntityTurretBaseNT$1 extends net.minecraftforge.items.ItemStackHandler {
  final int val$slotlimit;
    descriptor: I
  final com.hbm.tileentity.turret.TileEntityTurretBaseNT this$0;
    descriptor: Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;
  com.hbm.tileentity.turret.TileEntityTurretBaseNT$1(com.hbm.tileentity.turret.TileEntityTurretBaseNT, int, int);
    descriptor: (Lcom/hbm/tileentity/turret/TileEntityTurretBaseNT;II)V

  protected void onContentsChanged(int);
    descriptor: (I)V

  public int getSlotLimit(int);
    descriptor: (I)I
}
Compiled from "TileEntityTurretBaseNT.java"
public abstract class com.hbm.tileentity.turret.TileEntityTurretBaseNT extends com.hbm.tileentity.TileEntityMachineBase implements com.hbm.api.energymk2.IEnergyReceiverMK2,com.hbm.inventory.control_panel.IControllable,com.hbm.interfaces.IControlReceiver,net.minecraft.util.ITickable,li.cil.oc.api.network.SimpleComponent,com.hbm.api.redstoneoverradio.IRORInteractive,com.hbm.handler.CompatHandler$OCComponent {
  public double rotationYaw;
    descriptor: D
  public double rotationPitch;
    descriptor: D
  public double lastRotationYaw;
    descriptor: D
  public double lastRotationPitch;
    descriptor: D
  public double syncRotationYaw;
    descriptor: D
  public double syncRotationPitch;
    descriptor: D
  protected int turnProgress;
    descriptor: I
  public boolean isOn;
    descriptor: Z
  public boolean aligned;
    descriptor: Z
  public int searchTimer;
    descriptor: I
  public long power;
    descriptor: J
  public boolean targetPlayers;
    descriptor: Z
  public boolean targetAnimals;
    descriptor: Z
  public boolean targetMobs;
    descriptor: Z
  public boolean targetMachines;
    descriptor: Z
  public boolean isBlacklistMobFilter;
    descriptor: Z
  public boolean manualOverride;
    descriptor: Z
  public net.minecraft.entity.Entity target;
    descriptor: Lnet/minecraft/entity/Entity;
  public net.minecraft.util.math.Vec3d tPos;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public int stattrak;
    descriptor: I
  public int casingDelay;
    descriptor: I
  protected com.hbm.particle.SpentCasing cachedCasingConfig;
    descriptor: Lcom/hbm/particle/SpentCasing;
  public java.util.List<java.lang.String> mobFilter;
    descriptor: Ljava/util/List;
  protected java.util.List<java.lang.String> cachedWhitelist;
    descriptor: Ljava/util/List;
  protected java.util.List<net.minecraft.item.ItemStack> ammoStacks;
    descriptor: Ljava/util/List;
  public boolean hasPermission(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void receiveControl(net.minecraft.entity.player.EntityPlayerMP, net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/nbt/NBTTagCompound;)V

  public com.hbm.tileentity.turret.TileEntityTurretBaseNT();
    descriptor: ()V

  protected net.minecraftforge.items.ItemStackHandler getNewInventory(int, int);
    descriptor: (II)Lnet/minecraftforge/items/ItemStackHandler;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void manualSetup();
    descriptor: ()V

  public void func_73660_a();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void handleButtonPacket(int, int);
    descriptor: (II)V

  protected void updateConnections();
    descriptor: ()V

  public abstract void updateFiringTick();
    descriptor: ()V

  public com.hbm.items.weapon.sedna.BulletConfig getFirstConfigLoaded();
    descriptor: ()Lcom/hbm/items/weapon/sedna/BulletConfig;

  public void spawnBullet(com.hbm.items.weapon.sedna.BulletConfig, float);
    descriptor: (Lcom/hbm/items/weapon/sedna/BulletConfig;F)V

  public void consumeAmmo(com.hbm.inventory.RecipesCommon$ComparableStack);
    descriptor: (Lcom/hbm/inventory/RecipesCommon$ComparableStack;)V

  public java.util.List<java.lang.String> getWhitelist();
    descriptor: ()Ljava/util/List;

  public void addName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void removeName(int);
    descriptor: (I)V

  protected void seekNewTarget();
    descriptor: ()V

  protected void alignTurret();
    descriptor: ()V

  public void turnTowards(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)V

  public void turnTowardsAngle(double, double);
    descriptor: (DD)V

  public boolean entityInLOS(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean entityAcceptableTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public int getDecetorInterval();
    descriptor: ()I

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getHeightOffset();
    descriptor: ()D

  public double getBarrelLength();
    descriptor: ()D

  public boolean hasThermalVision();
    descriptor: ()Z

  public net.minecraft.util.math.Vec3d getTurretPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d byHorizontalIndexOffset();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getEntityPos(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  protected abstract java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.util.List<net.minecraft.item.ItemStack> getAmmoTypesForDisplay();
    descriptor: ()Ljava/util/List;

  public int[] getAccessibleSlotsFromSide(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)[I

  public boolean isItemValidForSlot(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public boolean hasPower();
    descriptor: ()Z

  public boolean isOn();
    descriptor: ()Z

  public void setPower(long);
    descriptor: (J)V

  public long getPower();
    descriptor: ()J

  public int getPowerScaled(int);
    descriptor: (I)I

  public long getConsumption();
    descriptor: ()J

  public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public double func_145833_n();
    descriptor: ()D

  public net.minecraft.util.math.BlockPos getControlPos();
    descriptor: ()Lnet/minecraft/util/math/BlockPos;

  public net.minecraft.world.World getControlWorld();
    descriptor: ()Lnet/minecraft/world/World;

  public static void openInventory(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public static void closeInventory(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean usesCasings();
    descriptor: ()Z

  public int casingDelay();
    descriptor: ()I

  protected net.minecraft.util.math.Vec3d getCasingSpawnPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  protected void spawnCasing();
    descriptor: ()V

  public void receiveEvent(net.minecraft.util.math.BlockPos, com.hbm.inventory.control_panel.ControlEvent);
    descriptor: (Lnet/minecraft/util/math/BlockPos;Lcom/hbm/inventory/control_panel/ControlEvent;)V

  public java.util.List<java.lang.String> getInEvents();
    descriptor: ()Ljava/util/List;

  public void func_145829_t();
    descriptor: ()V

  public void func_145843_s();
    descriptor: ()V

  public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Z

  public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Ljava/lang/Object;

  public java.lang.String getComponentName();
    descriptor: ()Ljava/lang/String;

  public java.lang.Object[] setActive(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] isActive(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] getEnergyInfo(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] getWhitelisted(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] addWhitelist(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] removeWhitelist(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] setTargeting(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] getTargeting(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] hasTarget(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] getAngle(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] isAligned(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] isBlacklistMobFilter(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] toggleBlacklistMobFilter(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] addMobFilter(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.Object[] removeMobFilter(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public boolean canConnectNode(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)Z

  public java.lang.String[] methods();
    descriptor: ()[Ljava/lang/String;

  public java.lang.Object[] invoke(java.lang.String, li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments) throws java.lang.Exception;
    descriptor: (Ljava/lang/String;Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;

  public java.lang.String[] getFunctionInfo();
    descriptor: ()[Ljava/lang/String;

  public java.lang.String runRORFunction(java.lang.String, java.lang.String[]);
    descriptor: (Ljava/lang/String;[Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "TileEntityTurretChekhov.java"
public class com.hbm.tileentity.turret.TileEntityTurretChekhov extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  int timer;
    descriptor: I
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  public float spin;
    descriptor: F
  public float lastSpin;
    descriptor: F
  private float accel;
    descriptor: F
  private boolean manual;
    descriptor: Z
  public com.hbm.tileentity.turret.TileEntityTurretChekhov();
    descriptor: ()V

  public long getMaxPower();
    descriptor: ()J

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getBarrelLength();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public void updateFiringTick();
    descriptor: ()V

  protected net.minecraft.util.math.Vec3d getCasingSpawnPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public int getDelay();
    descriptor: ()I

  public void func_73660_a();
    descriptor: ()V

  public void manualSetup();
    descriptor: ()V

  public boolean usesCasings();
    descriptor: ()Z

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretFriendly.java"
public class com.hbm.tileentity.turret.TileEntityTurretFriendly extends com.hbm.tileentity.turret.TileEntityTurretChekhov implements com.hbm.tileentity.IGUIProvider {
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  public com.hbm.tileentity.turret.TileEntityTurretFriendly();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public int getDelay();
    descriptor: ()I

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretFritz.java"
public class com.hbm.tileentity.turret.TileEntityTurretFritz extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.api.fluid.IFluidStandardReceiver,com.hbm.tileentity.IFluidCopiable,com.hbm.interfaces.IFFtoNTMF,com.hbm.tileentity.IGUIProvider,com.hbm.tileentity.IConnectionAnchors {
  public static int drain;
    descriptor: I
  private static boolean converted;
    descriptor: Z
  public com.hbm.inventory.fluid.tank.FluidTankNTM tank;
    descriptor: Lcom/hbm/inventory/fluid/tank/FluidTankNTM;
  public com.hbm.tileentity.turret.TileEntityTurretFritz();
    descriptor: ()V

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.util.List<net.minecraft.item.ItemStack> getAmmoTypesForDisplay();
    descriptor: ()Ljava/util/List;

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public void updateFiringTick();
    descriptor: ()V

  public int getDelay();
    descriptor: ()I

  public void func_73660_a();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public com.hbm.lib.DirPos[] getConPos();
    descriptor: ()[Lcom/hbm/lib/DirPos;

  protected void updateConnections();
    descriptor: ()V

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public int[] getAccessibleSlotsFromSide(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)[I

  public com.hbm.inventory.fluid.tank.FluidTankNTM[] getReceivingTanks();
    descriptor: ()[Lcom/hbm/inventory/fluid/tank/FluidTankNTM;

  public com.hbm.inventory.fluid.tank.FluidTankNTM[] getAllTanks();
    descriptor: ()[Lcom/hbm/inventory/fluid/tank/FluidTankNTM;

  public com.hbm.inventory.fluid.tank.FluidTankNTM getTankToPaste();
    descriptor: ()Lcom/hbm/inventory/fluid/tank/FluidTankNTM;

  public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Z

  public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Ljava/lang/Object;

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretHIMARS.java"
public final class com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode extends java.lang.Enum<com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode> {
  public static final com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode AUTO;
    descriptor: Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;
  public static final com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode MANUAL;
    descriptor: Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;
  public static final com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode[] VALUES;
    descriptor: [Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;
  private static final com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode[] $VALUES;
    descriptor: [Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;
  public static com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode[] values();
    descriptor: ()[Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;

  public static com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;

  private com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode();
    descriptor: (Ljava/lang/String;I)V

  private static com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode[] $values();
    descriptor: ()[Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretHIMARS.java"
public class com.hbm.tileentity.turret.TileEntityTurretHIMARS extends com.hbm.tileentity.turret.TileEntityTurretBaseArtillery implements com.hbm.tileentity.IGUIProvider {
  private static final int FIRE_DELAY_TICKS;
    descriptor: I
  public com.hbm.tileentity.turret.TileEntityTurretHIMARS$FiringMode mode;
    descriptor: Lcom/hbm/tileentity/turret/TileEntityTurretHIMARS$FiringMode;
  public int typeLoaded;
    descriptor: I
  public int ammo;
    descriptor: I
  public float crane;
    descriptor: F
  public float lastCrane;
    descriptor: F
  private int firingTimer;
    descriptor: I
  public com.hbm.tileentity.turret.TileEntityTurretHIMARS();
    descriptor: ()V

  public java.util.List<net.minecraft.item.ItemStack> getAmmoTypesForDisplay();
    descriptor: ()Ljava/util/List;

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public long getMaxPower();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public double getHeightOffset();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public boolean doLOSCheck();
    descriptor: ()Z

  protected void alignTurret();
    descriptor: ()V

  private net.minecraft.item.ItemStack getSpareRocket();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  public boolean hasAmmo();
    descriptor: ()Z

  public void spawnShell(int);
    descriptor: (I)V

  public void handleButtonPacket(int, int);
    descriptor: (II)V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  public java.lang.Object[] addCoords(li.cil.oc.api.machine.Context, li.cil.oc.api.machine.Arguments);
    descriptor: (Lli/cil/oc/api/machine/Context;Lli/cil/oc/api/machine/Arguments;)[Ljava/lang/Object;
}
Compiled from "TileEntityTurretHoward.java"
public class com.hbm.tileentity.turret.TileEntityTurretHoward extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  int loaded;
    descriptor: I
  int timer;
    descriptor: I
  public float spin;
    descriptor: F
  public float lastSpin;
    descriptor: F
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  public com.hbm.tileentity.turret.TileEntityTurretHoward();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getHeightOffset();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getBarrelLength();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public long getConsumption();
    descriptor: ()J

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  protected net.minecraft.util.math.Vec3d getCasingSpawnPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public boolean usesCasings();
    descriptor: ()Z

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretHowardDamaged.java"
public class com.hbm.tileentity.turret.TileEntityTurretHowardDamaged extends com.hbm.tileentity.turret.TileEntityTurretHoward {
  public com.hbm.tileentity.turret.TileEntityTurretHowardDamaged();
    descriptor: ()V

  public boolean hasPower();
    descriptor: ()Z

  public boolean isOn();
    descriptor: ()Z

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public boolean hasThermalVision();
    descriptor: ()Z

  public boolean entityAcceptableTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void updateFiringTick();
    descriptor: ()V
}
Compiled from "TileEntityTurretJeremy.java"
public class com.hbm.tileentity.turret.TileEntityTurretJeremy extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  private static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  public int timer;
    descriptor: I
  public int reload;
    descriptor: I
  public com.hbm.tileentity.turret.TileEntityTurretJeremy();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  protected net.minecraft.util.math.Vec3d getCasingSpawnPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  protected void spawnCasing();
    descriptor: ()V

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public boolean usesCasings();
    descriptor: ()Z

  public int casingDelay();
    descriptor: ()I

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretMaxwell.java"
public class com.hbm.tileentity.turret.TileEntityTurretMaxwell extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider,com.hbm.tileentity.IUpgradeInfoProvider {
  public int beam;
    descriptor: I
  public double lastDist;
    descriptor: D
  private boolean shot;
    descriptor: Z
  int redLevel;
    descriptor: I
  int greenLevel;
    descriptor: I
  int blueLevel;
    descriptor: I
  int blackLevel;
    descriptor: I
  int pinkLevel;
    descriptor: I
  boolean _5g;
    descriptor: Z
  boolean screm;
    descriptor: Z
  int checkDelay;
    descriptor: I
  private net.minecraft.util.math.AxisAlignedBB bb;
    descriptor: Lnet/minecraft/util/math/AxisAlignedBB;
  public com.hbm.tileentity.turret.TileEntityTurretMaxwell();
    descriptor: ()V

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.util.List<net.minecraft.item.ItemStack> getAmmoTypesForDisplay();
    descriptor: ()Ljava/util/List;

  public boolean canProvideInfo(com.hbm.items.machine.ItemMachineUpgrade$UpgradeType, int, boolean);
    descriptor: (Lcom/hbm/items/machine/ItemMachineUpgrade$UpgradeType;IZ)Z

  public void provideInfo(com.hbm.items.machine.ItemMachineUpgrade$UpgradeType, int, java.util.List<java.lang.String>, boolean);
    descriptor: (Lcom/hbm/items/machine/ItemMachineUpgrade$UpgradeType;ILjava/util/List;Z)V

  public java.util.HashMap<com.hbm.items.machine.ItemMachineUpgrade$UpgradeType, java.lang.Integer> getValidUpgrades();
    descriptor: ()Ljava/util/HashMap;

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public long getConsumption();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getHeightOffset();
    descriptor: ()D

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  private static java.lang.String jvmdowngrader$concat$provideInfo$1(java.lang.String, int);
    descriptor: (Ljava/lang/String;I)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$provideInfo$1(int);
    descriptor: (I)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$provideInfo$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$provideInfo$2(int);
    descriptor: (I)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$provideInfo$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$provideInfo$2(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "TileEntityTurretRichard.java"
public class com.hbm.tileentity.turret.TileEntityTurretRichard extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  int timer;
    descriptor: I
  public int loaded;
    descriptor: I
  int reload;
    descriptor: I
  public com.hbm.tileentity.turret.TileEntityTurretRichard();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getTurretDepression();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getBarrelLength();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public double getDecetorGrace();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void spawnBullet(com.hbm.items.weapon.sedna.BulletConfig, float);
    descriptor: (Lcom/hbm/items/weapon/sedna/BulletConfig;F)V

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretSentry.java"
public class com.hbm.tileentity.turret.TileEntityTurretSentry extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  protected boolean didJustShootLeft;
    descriptor: Z
  protected boolean retractingLeft;
    descriptor: Z
  public double barrelLeftPos;
    descriptor: D
  public double lastBarrelLeftPos;
    descriptor: D
  protected boolean didJustShootRight;
    descriptor: Z
  protected boolean retractingRight;
    descriptor: Z
  public double barrelRightPos;
    descriptor: D
  public double lastBarrelRightPos;
    descriptor: D
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  boolean shotSide;
    descriptor: Z
  int timer;
    descriptor: I
  protected static com.hbm.handler.CasingEjector ejector;
    descriptor: Lcom/hbm/handler/CasingEjector;
  public com.hbm.tileentity.turret.TileEntityTurretSentry();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getTurretDepression();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getDecetorGrace();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public long getConsumption();
    descriptor: ()J

  public double getBarrelLength();
    descriptor: ()D

  public double getAcceptableInaccuracy();
    descriptor: ()D

  public boolean hasThermalVision();
    descriptor: ()Z

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  protected net.minecraft.util.math.Vec3d getCasingSpawnPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  protected com.hbm.handler.CasingEjector getEjector();
    descriptor: ()Lcom/hbm/handler/CasingEjector;

  public boolean usesCasings();
    descriptor: ()Z

  protected void seekNewTarget();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  protected void updateConnections();
    descriptor: ()V

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public com.hbm.inventory.gui.GuiInfoContainer provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lcom/hbm/inventory/gui/GuiInfoContainer;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityTurretSentryDamaged.java"
public class com.hbm.tileentity.turret.TileEntityTurretSentryDamaged extends com.hbm.tileentity.turret.TileEntityTurretSentry {
  public com.hbm.tileentity.turret.TileEntityTurretSentryDamaged();
    descriptor: ()V

  public boolean hasPower();
    descriptor: ()Z

  public boolean isOn();
    descriptor: ()Z

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public boolean entityAcceptableTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void updateFiringTick();
    descriptor: ()V
}
Compiled from "TileEntityTurretTauon.java"
public class com.hbm.tileentity.turret.TileEntityTurretTauon extends com.hbm.tileentity.turret.TileEntityTurretBaseNT implements com.hbm.tileentity.IGUIProvider {
  static java.util.List<java.lang.Integer> configs;
    descriptor: Ljava/util/List;
  int timer;
    descriptor: I
  public int beam;
    descriptor: I
  public float spin;
    descriptor: F
  public float lastSpin;
    descriptor: F
  public double lastDist;
    descriptor: D
  private boolean shot;
    descriptor: Z
  public com.hbm.tileentity.turret.TileEntityTurretTauon();
    descriptor: ()V

  protected java.util.List<java.lang.Integer> getAmmoList();
    descriptor: ()Ljava/util/List;

  public java.lang.String getDefaultName();
    descriptor: ()Ljava/lang/String;

  public double getDecetorGrace();
    descriptor: ()D

  public double getTurretYawSpeed();
    descriptor: ()D

  public double getTurretPitchSpeed();
    descriptor: ()D

  public double getTurretElevation();
    descriptor: ()D

  public double getTurretDepression();
    descriptor: ()D

  public double getDecetorRange();
    descriptor: ()D

  public double getBarrelLength();
    descriptor: ()D

  public long getMaxPower();
    descriptor: ()J

  public long getConsumption();
    descriptor: ()J

  public void func_73660_a();
    descriptor: ()V

  public void updateFiringTick();
    descriptor: ()V

  public void serialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void deserialize(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  static {};
    descriptor: ()V
}
```

### mcheliJar

Archive `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\mcheli-ce-1.5.1.jar`. SHA-256 `542EA20D11639FD05FDDA23DB260E97E71910F0C2936DCCD060C8FD9DD1D58AC`.
Command `javap -p -s -classpath "D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\mcheli-ce-1.5.1.jar" <classes listed below>`.
```text
Compiled from "MCH_AircraftInfo.java"
public abstract class com.norwood.mcheli.aircraft.MCH_AircraftInfo extends com.norwood.mcheli.MCH_BaseInfo implements com.norwood.mcheli.helper.info.IItemContent {
  public final java.lang.String name;
    descriptor: Ljava/lang/String;
  public final java.util.List<net.minecraft.item.crafting.IRecipe> recipe;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet> weaponSetList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_SeatInfo> seatList;
    descriptor: Ljava/util/List;
  public final java.util.List<java.lang.Integer[]> exclusionSeatList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.hud.MCH_Hud> hudList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_BoundingBox> extraBoundingBox;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Wheel> wheels;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_SeatRackInfo> entityRackList;
    descriptor: Ljava/util/List;
  public final com.norwood.mcheli.aircraft.MCH_MobDropOption mobDropOption;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_MobDropOption;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RepellingHook> repellingHooks;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RideRack> rideRacks;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$ParticleSplash> particleSplashs;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$SearchLight> searchLights;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$CameraPosition> cameraPosition;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Hatch> hatchList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Camera> cameraList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon> partWeapon;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponBay> partWeaponBay;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponBay> partTurretWeaponBay;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Canopy> canopyList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$LandingGear> landingGear;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Throttle> partThrottle;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RotPart> partRotPart;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$TurretRotPart> partTurretRotPart;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$CrawlerTrack> partCrawlerTrack;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$TrackRoller> partTrackRoller;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWheel> partWheel;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWheel> partSteeringWheel;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Hatch> lightHatchList;
    descriptor: Ljava/util/List;
  private final java.util.List<java.lang.String> textureNameList;
    descriptor: Ljava/util/List;
  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Flare flare;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Flare;
  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Chaff chaff;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Chaff;
  public java.lang.String displayName;
    descriptor: Ljava/lang/String;
  public java.util.HashMap<java.lang.String, java.lang.String> displayNameLang;
    descriptor: Ljava/util/HashMap;
  public int itemID;
    descriptor: I
  public java.util.List<java.lang.String> recipeString;
    descriptor: Ljava/util/List;
  public boolean isShapedRecipe;
    descriptor: Z
  public java.lang.String category;
    descriptor: Ljava/lang/String;
  public boolean creativeOnly;
    descriptor: Z
  public boolean invulnerable;
    descriptor: Z
  public boolean isEnableGunnerMode;
    descriptor: Z
  public int cameraZoom;
    descriptor: I
  public boolean isEnableConcurrentGunnerMode;
    descriptor: Z
  public boolean isEnableNightVision;
    descriptor: Z
  public boolean isEnableEntityRadar;
    descriptor: Z
  public boolean isEnableEjectionSeat;
    descriptor: Z
  public boolean isEnableParachuting;
    descriptor: Z
  public float bodyHeight;
    descriptor: F
  public float bodyWidth;
    descriptor: F
  public boolean isFloat;
    descriptor: Z
  public float floatOffset;
    descriptor: F
  public float gravity;
    descriptor: F
  public float gravityInWater;
    descriptor: F
  public float weight;
    descriptor: F
  public float maximumExternalPayloadCapacity;
    descriptor: F
  public float externalPayloadMassLimit;
    descriptor: F
  public int maxHp;
    descriptor: I
  public float armorMinDamage;
    descriptor: F
  public float armorMaxDamage;
    descriptor: F
  public float armorDamageFactor;
    descriptor: F
  public boolean enableBack;
    descriptor: Z
  public int inventorySize;
    descriptor: I
  public boolean isUAV;
    descriptor: Z
  public boolean isSmallUAV;
    descriptor: Z
  public boolean isNewUAV;
    descriptor: Z
  public boolean isTargetDrone;
    descriptor: Z
  public int uavRange;
    descriptor: I
  public float autoPilotRot;
    descriptor: F
  public float onGroundPitch;
    descriptor: F
  public boolean canMoveOnGround;
    descriptor: Z
  public boolean canRotOnGround;
    descriptor: Z
  public com.norwood.mcheli.hud.MCH_Hud hudTvMissile;
    descriptor: Lcom/norwood/mcheli/hud/MCH_Hud;
  public float damageFactor;
    descriptor: F
  public float submergedDamageHeight;
    descriptor: F
  public boolean regeneration;
    descriptor: Z
  public int maxFuel;
    descriptor: I
  public float fuelConsumption;
    descriptor: F
  public float fuelSupplyRange;
    descriptor: F
  public java.lang.String fuelSupplyType;
    descriptor: Ljava/lang/String;
  public float ammoSupplyRange;
    descriptor: F
  public float repairOtherVehiclesRange;
    descriptor: F
  public int repairOtherVehiclesValue;
    descriptor: I
  public float stealth;
    descriptor: F
  public boolean canRide;
    descriptor: Z
  public float entityWidth;
    descriptor: F
  public float entityHeight;
    descriptor: F
  public float entityPitch;
    descriptor: F
  public float entityRoll;
    descriptor: F
  public float stepHeight;
    descriptor: F
  public int mobSeatNum;
    descriptor: I
  public int entityRackNum;
    descriptor: I
  public float rotorSpeed;
    descriptor: F
  public boolean enableSeaSurfaceParticle;
    descriptor: Z
  public float pivotTurnThrottle;
    descriptor: F
  public float trackRollerRot;
    descriptor: F
  public float partWheelRot;
    descriptor: F
  public float onGroundPitchFactor;
    descriptor: F
  public float onGroundRollFactor;
    descriptor: F
  public net.minecraft.util.math.Vec3d turretPosition;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public boolean defaultFreelook;
    descriptor: Z
  public net.minecraft.util.math.Vec3d unmountPosition;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public float thirdPersonDist;
    descriptor: F
  public float markerWidth;
    descriptor: F
  public float markerHeight;
    descriptor: F
  public float bbZmin;
    descriptor: F
  public float bbZmax;
    descriptor: F
  public float bbZ;
    descriptor: F
  public boolean alwaysCameraView;
    descriptor: Z
  public float cameraRotationSpeed;
    descriptor: F
  public float speed;
    descriptor: F
  public float motionFactor;
    descriptor: F
  public float mobilityYaw;
    descriptor: F
  public float mobilityPitch;
    descriptor: F
  public float mobilityRoll;
    descriptor: F
  public float mobilityYawOnGround;
    descriptor: F
  public float minRotationPitch;
    descriptor: F
  public float maxRotationPitch;
    descriptor: F
  public float minRotationRoll;
    descriptor: F
  public float maxRotationRoll;
    descriptor: F
  public boolean limitRotation;
    descriptor: Z
  public float throttleUpDown;
    descriptor: F
  public float throttleUpDownOnEntity;
    descriptor: F
  public int textureCount;
    descriptor: I
  public float particlesScale;
    descriptor: F
  public boolean hideEntity;
    descriptor: Z
  public boolean smoothShading;
    descriptor: Z
  public net.minecraft.util.ResourceLocation soundMove;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public float soundVolume;
    descriptor: F
  public float soundPitch;
    descriptor: F
  public float soundRange;
    descriptor: F
  public com.norwood.mcheli.helper.client.IModelCustom model;
    descriptor: Lcom/norwood/mcheli/helper/client/IModelCustom;
  public com.norwood.mcheli.RadarType radarType;
    descriptor: Lcom/norwood/mcheli/RadarType;
  public com.norwood.mcheli.RWRType rwrType;
    descriptor: Lcom/norwood/mcheli/RWRType;
  public java.lang.String nameOnModernAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnAdvancedAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnEarlyAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnModernASRadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnEarlyASRadar;
    descriptor: Ljava/lang/String;
  public float explosionSizeByCrash;
    descriptor: F
  public float throttleDownFactor;
    descriptor: F
  public int chaffUseTime;
    descriptor: I
  public int chaffWaitTime;
    descriptor: I
  public boolean enableMaintenance;
    descriptor: Z
  public int maintenanceUseTime;
    descriptor: I
  public int maintenanceWaitTime;
    descriptor: I
  public int engineShutdownThreshold;
    descriptor: I
  public int apsUseTime;
    descriptor: I
  public int apsWaitTime;
    descriptor: I
  public int apsRange;
    descriptor: I
  public boolean hasAPS;
    descriptor: Z
  public boolean hasRWR;
    descriptor: Z
  public boolean enableRadar;
    descriptor: Z
  public boolean passiveRadar;
    descriptor: Z
  public float radarMaxTargetRange;
    descriptor: F
  public float radarScanAzimuthDeg;
    descriptor: F
  public float radarPanelFillAlpha;
    descriptor: F
  public boolean radarFollowTurretYaw;
    descriptor: Z
  public float radarScanElevationDeg;
    descriptor: F
  public int radarScanTick;
    descriptor: I
  public float radarDetectChanceBase;
    descriptor: F
  public float radarGainNearFactor;
    descriptor: F
  public float radarGainFarFactor;
    descriptor: F
  public float radarRcsFrontFactor;
    descriptor: F
  public float radarRcsSideFactor;
    descriptor: F
  public float radarRcsRearFactor;
    descriptor: F
  public float radarRcsTimeFactor;
    descriptor: F
  public int radarContactHoldTick;
    descriptor: I
  public java.lang.String radarElevationReference;
    descriptor: Ljava/lang/String;
  public java.lang.String radarElevationCoverage;
    descriptor: Ljava/lang/String;
  public boolean enableBVR;
    descriptor: Z
  public float radarMinScanAltitude;
    descriptor: F
  public float radarMaxScanAltitude;
    descriptor: F
  public java.lang.String radarSearchType;
    descriptor: Ljava/lang/String;
  public float radarTrackAzimuthDeg;
    descriptor: F
  public float radarTrackElevationDeg;
    descriptor: F
  public int radarRetargetCooldownTick;
    descriptor: I
  public java.lang.String nameOnRWR;
    descriptor: Ljava/lang/String;
  public boolean enableECMJammer;
    descriptor: Z
  public int ecmJammerWaitTime;
    descriptor: I
  public int ecmJammerUseTime;
    descriptor: I
  public int ecmJammerType;
    descriptor: I
  public int hudType;
    descriptor: I
  public int weaponGroupType;
    descriptor: I
  public float armorExplosionDamageMultiplier;
    descriptor: F
  public boolean hasPhotoelectricJammer;
    descriptor: Z
  public boolean hasDIRCM;
    descriptor: Z
  public final java.util.List<java.lang.Float> impactAngleThresholds;
    descriptor: Ljava/util/List;
  public final java.util.List<java.lang.Float> impactAngleCoefficients;
    descriptor: Ljava/util/List;
  public float impactRicochetStartAngle;
    descriptor: F
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$SignMarker> signMarkers;
    descriptor: Ljava/util/List;
  public float oneProbeScale;
    descriptor: F
  public boolean fuelSupplyInfinite;
    descriptor: Z
  public boolean electric;
    descriptor: Z
  public boolean allowBattery;
    descriptor: Z
  protected java.util.Map<java.lang.String, java.lang.Float> fluidType;
    descriptor: Ljava/util/Map;
  private java.lang.String lastWeaponType;
    descriptor: Ljava/lang/String;
  private int lastWeaponIndex;
    descriptor: I
  private com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon lastWeaponPart;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;
  private java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> hudCache;
    descriptor: Ljava/util/List;
  public float getPayloadMassLimit();
    descriptor: ()F

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo(com.norwood.mcheli.helper.addon.AddonResourceLocation, java.lang.String, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/helper/addon/AddonResourceLocation;Ljava/lang/String;Ljava/lang/String;)V

  public static java.lang.String[] getCannotReloadItem();
    descriptor: ()[Ljava/lang/String;

  public boolean isFuelValid(net.minecraftforge.fluids.FluidStack);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;)Z

  public float getFuelConsumption(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> getHudCache();
    descriptor: ()Ljava/util/List;

  private java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> buildHudCache();
    descriptor: ()Ljava/util/List;

  public net.minecraft.item.ItemStack getItemStack();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public abstract java.lang.String getDirectoryName();
    descriptor: ()Ljava/lang/String;

  public abstract java.lang.String getKindName();
    descriptor: ()Ljava/lang/String;

  public float getDefaultSoundRange();
    descriptor: ()F

  public java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Wheel> getDefaultWheelList();
    descriptor: ()Ljava/util/List;

  public float getDefaultRotorSpeed();
    descriptor: ()F

  private float getDefaultStepHeight();
    descriptor: ()F

  public boolean haveRepellingHook();
    descriptor: ()Z

  public boolean haveFlare();
    descriptor: ()Z

  public boolean haveAPS();
    descriptor: ()Z

  public boolean haveMaintenance();
    descriptor: ()Z

  public boolean haveECMJammer();
    descriptor: ()Z

  public boolean haveCanopy();
    descriptor: ()Z

  public boolean haveLandingGear();
    descriptor: ()Z

  public abstract java.lang.String getDefaultHudName(int);
    descriptor: (I)Ljava/lang/String;

  public boolean validate() throws java.lang.Exception;
    descriptor: ()Z

  private void ensureImpactDamageDefaults();
    descriptor: ()V

  public float getImpactDamageCoefficient(float);
    descriptor: (F)F

  public boolean shouldRicochetByImpactAngle(float);
    descriptor: (F)Z

  public int getInfo_MaxSeatNum();
    descriptor: ()I

  public int getNumSeatAndRack();
    descriptor: ()I

  public int getNumSeat();
    descriptor: ()I

  public int getNumRack();
    descriptor: ()I

  public int getNumHud();
    descriptor: ()I

  public float getMaxSpeed();
    descriptor: ()F

  public float getMinRotationPitch();
    descriptor: ()F

  public float getMaxRotationPitch();
    descriptor: ()F

  public float getMinRotationRoll();
    descriptor: ()F

  public float getMaxRotationRoll();
    descriptor: ()F

  public int getDefaultMaxZoom();
    descriptor: ()I

  public boolean haveHatch();
    descriptor: ()Z

  public boolean havePartCamera();
    descriptor: ()Z

  public boolean havePartThrottle();
    descriptor: ()Z

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet getWeaponSetById(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$WeaponSet;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getWeaponById(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public int getWeaponIdByName(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getWeaponByName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public void addTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet getOrCreateWeaponSet(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$WeaponSet;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon getLastWeaponPart();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;

  public void setLastWeaponPart(com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;)V

  public int getWeaponCount();
    descriptor: ()I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$CrawlerTrack createCrawlerTrack(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$CrawlerTrack;

  public java.lang.String getTextureName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getNextTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public boolean canReloadItem(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public boolean haveChaff();
    descriptor: ()Z

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public void onPostReload();
    descriptor: ()V

  public void setFluidType(java.util.Map<java.lang.String, java.lang.Float>);
    descriptor: (Ljava/util/Map;)V

  public java.util.Map<java.lang.String, java.lang.Float> getFluidType();
    descriptor: ()Ljava/util/Map;

  private static java.lang.String jvmdowngrader$concat$toString$1(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, int, java.lang.String, boolean, java.lang.String, boolean, boolean, boolean, int, boolean, boolean, boolean, boolean, boolean, float, float, boolean, float, float, float, int, float, float, float, boolean, int, boolean, boolean, boolean, boolean, float, float, boolean, boolean, java.lang.String, float, float, boolean, int, float, float, float, float, int, float, boolean, float, float, float, float, float, int, int, float, boolean, float, float, float, float, float, java.lang.String, boolean, java.lang.String, float, float, float, float);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;ZLjava/lang/String;ZZZIZZZZZFFZFFFIFFFZIZZZZFFZZLjava/lang/String;FFZIFFFFIFZFFFFFIIFZFFFFFLjava/lang/String;ZLjava/lang/String;FFFF)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$toString$1(float, float, boolean, float, float, float, float, float, float, float, float, float, float, float, boolean, float, float, int, float, boolean, boolean, java.lang.String, float, float, float, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, float, float, int, int, int, int, int, int, int, int, float, java.lang.String, int, java.lang.String);
    descriptor: (FFZFFFFFFFFFFFZFFIFZZLjava/lang/String;FFFLjava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;FFIIIIIIIIFLjava/lang/String;ILjava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$toString$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "MCH_EntityAircraft.java"
public abstract class com.norwood.mcheli.aircraft.MCH_EntityAircraft extends com.norwood.mcheli.wrapper.W_EntityContainer implements com.cleanroommc.modularui.api.IGuiHolder<com.norwood.mcheli.factories.AircraftGuiData>, com.norwood.mcheli.weapon.MCH_IEntityLockChecker, com.norwood.mcheli.aircraft.MCH_IEntityCanRideAircraft, net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData, com.norwood.mcheli.helper.entity.IEntitySinglePassenger, com.norwood.mcheli.helper.entity.ITargetMarkerObject, net.minecraftforge.fluids.capability.IFluidHandler, com.norwood.mcheli.uav.IPairableUav {
  public static final int CMN_ID_GUNNER_STATUS;
    descriptor: I
  public static final int CMN_ID_RADAR_ENABLED;
    descriptor: I
  public static final int CMN_ID_MORTAR_RADAR_ENABLED;
    descriptor: I
  public static final int CMN_ID_ECM_JAMMER_ENABLED;
    descriptor: I
  protected static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> PART_STAT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> DAMAGE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> UAV_STATION;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> STATUS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> USE_WEAPON;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> FUEL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> ROT_ROLL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> THROTTLE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> ID_TYPE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> TEXTURE_NAME;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> FUEL_FF;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> COMMAND;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> HARDPOINT_PAYLOAD_STATE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> HARDPOINT_PAYLOAD_MASS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> HARDPOINT_PAYLOAD_REVISION;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> UNMAPPED_PAYLOAD_COUNT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> ERA_STATE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final com.norwood.mcheli.aircraft.MCH_EntitySeat[] seatsDummy;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;
  private static final int EXTRA_BOUNDING_BOX_CACHE_TICKS;
    descriptor: I
  public final com.norwood.mcheli.MCH_LowPassFilterFloat lowPassPartialTicks;
    descriptor: Lcom/norwood/mcheli/MCH_LowPassFilterFloat;
  public final com.norwood.mcheli.aircraft.MCH_MissileDetector missileDetector;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_MissileDetector;
  public final com.norwood.mcheli.MCH_Camera camera;
    descriptor: Lcom/norwood/mcheli/MCH_Camera;
  public final java.util.HashMap<net.minecraft.entity.Entity, java.lang.Integer> noCollisionEntities;
    descriptor: Ljava/util/HashMap;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_EntityAircraft$UnmountReserve> listUnmountReserve;
    descriptor: Ljava/util/List;
  protected final com.norwood.mcheli.weapon.MCH_WeaponSet dummyWeapon;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponSet;
  protected final com.norwood.mcheli.aircraft.MCH_SoundUpdater soundUpdater;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_SoundUpdater;
  private final com.norwood.mcheli.MCH_Queue<net.minecraft.util.math.Vec3d> prevPosition;
    descriptor: Lcom/norwood/mcheli/MCH_Queue;
  private final com.norwood.mcheli.flare.MCH_Flare flareDv;
    descriptor: Lcom/norwood/mcheli/flare/MCH_Flare;
  private final com.norwood.mcheli.flare.MCH_APS apsDv;
    descriptor: Lcom/norwood/mcheli/flare/MCH_APS;
  private final com.norwood.mcheli.aircraft.MCH_Radar entityRadar;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Radar;
  private final com.norwood.mcheli.aircraft.MCH_EntityHitBox pilotSeat;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_EntityHitBox;
  private final com.norwood.mcheli.aircraft.MCH_AircraftInventory inventory;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;
  public boolean isRequestedSyncStatus;
    descriptor: Z
  public double currentSpeed;
    descriptor: D
  public float rotationRoll;
    descriptor: F
  public float prevRotationRoll;
    descriptor: F
  public org.joml.Quaternionf orientation;
    descriptor: Lorg/joml/Quaternionf;
  public org.joml.Quaternionf freeLookOffset;
    descriptor: Lorg/joml/Quaternionf;
  public boolean aircraftRollRev;
    descriptor: Z
  public boolean aircraftRotChanged;
    descriptor: Z
  public float throttleBack;
    descriptor: F
  public double beforeHoverThrottle;
    descriptor: D
  public boolean throttleUp;
    descriptor: Z
  public boolean throttleDown;
    descriptor: Z
  public boolean moveLeft;
    descriptor: Z
  public boolean moveRight;
    descriptor: Z
  public float[] rotCrawlerTrack;
    descriptor: [F
  public float[] prevRotCrawlerTrack;
    descriptor: [F
  public float[] throttleCrawlerTrack;
    descriptor: [F
  public float[] rotTrackRoller;
    descriptor: [F
  public float[] prevRotTrackRoller;
    descriptor: [F
  public float rotWheel;
    descriptor: F
  public float prevRotWheel;
    descriptor: F
  public float rotYawWheel;
    descriptor: F
  public float prevRotYawWheel;
    descriptor: F
  public com.norwood.mcheli.flare.MCH_Chaff chaff;
    descriptor: Lcom/norwood/mcheli/flare/MCH_Chaff;
  public int chaffUseTime;
    descriptor: I
  public int recoilCount;
    descriptor: I
  public float recoilYaw;
    descriptor: F
  public float recoilValue;
    descriptor: F
  public int ironCurtainRunningTick;
    descriptor: I
  public float ironCurtainLastFactor;
    descriptor: F
  public float ironCurtainCurrentFactor;
    descriptor: F
  public int ironCurtainWaveTimer;
    descriptor: I
  public int brightness;
    descriptor: I
  public int waitMountEntity;
    descriptor: I
  public boolean keepOnRideRotation;
    descriptor: Z
  public float lastRiderYaw;
    descriptor: F
  public float prevLastRiderYaw;
    descriptor: F
  public float lastRiderPitch;
    descriptor: F
  public float prevLastRiderPitch;
    descriptor: F
  public int repairCount;
    descriptor: I
  public int beforeDamageTaken;
    descriptor: I
  public int timeSinceHit;
    descriptor: I
  public int serverNoMoveCount;
    descriptor: I
  public net.minecraft.entity.Entity lastAttackedEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public float rotDestroyedYaw;
    descriptor: F
  public float rotDestroyedPitch;
    descriptor: F
  public float rotDestroyedRoll;
    descriptor: F
  public int damageSinceDestroyed;
    descriptor: I
  public boolean isFirstDamageSmoke;
    descriptor: Z
  public net.minecraft.util.math.Vec3d[] prevDamageSmokePos;
    descriptor: [Lnet/minecraft/util/math/Vec3d;
  public com.norwood.mcheli.aircraft.MCH_Parts partHatch;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_Parts partCanopy;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_Parts partLandingGear;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_EntityAircraft$WeaponBay[] weaponBays;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft$WeaponBay;
  public float[] rotPartRotation;
    descriptor: [F
  public float[] prevRotPartRotation;
    descriptor: [F
  public float lastSearchLightYaw;
    descriptor: F
  public float lastSearchLightPitch;
    descriptor: F
  public float rotLightHatch;
    descriptor: F
  public float prevRotLightHatch;
    descriptor: F
  public com.norwood.mcheli.aircraft.MCH_BoundingBox[] extraBoundingBox;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;
  public java.lang.String lastBBName;
    descriptor: Ljava/lang/String;
  public float lastBBDamageFactor;
    descriptor: F
  public com.norwood.mcheli.aircraft.MCH_BoundingBox lastBBHit;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;
  public float ropesLength;
    descriptor: F
  public double prevLandInDistance;
    descriptor: D
  public net.minecraft.util.math.Vec3d impactPos;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public net.minecraft.util.math.Vec3d prevImpactPos;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public float thirdPersonDist;
    descriptor: F
  public boolean cs_dismountAll;
    descriptor: Z
  public boolean cs_heliAutoThrottleDown;
    descriptor: Z
  public boolean cs_planeAutoThrottleDown;
    descriptor: Z
  public boolean cs_tankAutoThrottleDown;
    descriptor: Z
  public boolean canRideRackStatus;
    descriptor: Z
  public int ecmJammerRunningTick;
    descriptor: I
  public int ecmJammerWaitTick;
    descriptor: I
  public int jammingTick;
    descriptor: I
  protected double velocityX;
    descriptor: D
  protected double velocityY;
    descriptor: D
  protected double velocityZ;
    descriptor: D
  protected double aircraftX;
    descriptor: D
  protected double aircraftY;
    descriptor: D
  protected double aircraftZ;
    descriptor: D
  protected double aircraftYaw;
    descriptor: D
  protected double aircraftPitch;
    descriptor: D
  protected int aircraftPosRotInc;
    descriptor: I
  protected com.norwood.mcheli.weapon.MCH_WeaponSet[] weapons;
    descriptor: [Lcom/norwood/mcheli/weapon/MCH_WeaponSet;
  protected int[] currentWeaponID;
    descriptor: [I
  protected int useWeaponStat;
    descriptor: I
  protected net.minecraft.entity.Entity lastRiddenByEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  protected net.minecraft.entity.Entity lastRidingEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  protected boolean isGunnerMode;
    descriptor: Z
  protected boolean isGunnerModeOtherSeat;
    descriptor: Z
  protected boolean isGunnerFreeLookMode;
    descriptor: Z
  protected int hitStatus;
    descriptor: I
  private int commonStatus;
    descriptor: I
  private double currentThrottle;
    descriptor: D
  private double prevCurrentThrottle;
    descriptor: D
  private int currentFlareIndex;
    descriptor: I
  private com.norwood.mcheli.weapon.MCH_EntityTvMissile TVmissile;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;
  private int radarRotate;
    descriptor: I
  private int cameraId;
    descriptor: I
  private com.norwood.mcheli.aircraft.MCH_EntitySeat[] seats;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;
  private com.norwood.mcheli.aircraft.MCH_SeatInfo[] seatsInfo;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;
  private boolean switchSeat;
    descriptor: Z
  private int seatSearchCount;
    descriptor: I
  private boolean detachedWeaponAimActive;
    descriptor: Z
  private float detachedWeaponAimYaw;
    descriptor: F
  private float prevDetachedWeaponAimYaw;
    descriptor: F
  private float detachedWeaponAimPitch;
    descriptor: F
  private float prevDetachedWeaponAimPitch;
    descriptor: F
  private boolean packetWeaponUserAimActive;
    descriptor: Z
  private net.minecraft.entity.Entity packetWeaponUserAimUser;
    descriptor: Lnet/minecraft/entity/Entity;
  private float packetWeaponUserYaw;
    descriptor: F
  private float packetWeaponUserPitch;
    descriptor: F
  private net.minecraft.entity.Entity[] partEntities;
    descriptor: [Lnet/minecraft/entity/Entity;
  private net.minecraft.util.math.AxisAlignedBB[] cachedExtraCollisionBoxes;
    descriptor: [Lnet/minecraft/util/math/AxisAlignedBB;
  private net.minecraft.util.math.AxisAlignedBB cachedExtraCollisionSweepBox;
    descriptor: Lnet/minecraft/util/math/AxisAlignedBB;
  private int extraBoundingBoxStationaryTicks;
    descriptor: I
  private boolean sampledExtraBoundingBoxTransform;
    descriptor: Z
  private double lastExtraBoundingBoxPosX;
    descriptor: D
  private double lastExtraBoundingBoxPosY;
    descriptor: D
  private double lastExtraBoundingBoxPosZ;
    descriptor: D
  private float lastExtraBoundingBoxYaw;
    descriptor: F
  private float lastExtraBoundingBoxPitch;
    descriptor: F
  private float lastExtraBoundingBoxRoll;
    descriptor: F
  private java.lang.String eraStateForSync;
    descriptor: Ljava/lang/String;
  private net.minecraft.nbt.NBTTagList hardpointPayloads;
    descriptor: Lnet/minecraft/nbt/NBTTagList;
  private net.minecraft.entity.Entity payloadOperator;
    descriptor: Lnet/minecraft/entity/Entity;
  private int selectedPayloadSlot;
    descriptor: I
  private java.lang.String cachedClientPayloadState;
    descriptor: Ljava/lang/String;
  private net.minecraft.nbt.NBTTagList cachedClientPayloads;
    descriptor: Lnet/minecraft/nbt/NBTTagList;
  private com.norwood.mcheli.uav.IUavStation uavStation;
    descriptor: Lcom/norwood/mcheli/uav/IUavStation;
  private java.util.UUID pairedStationId;
    descriptor: Ljava/util/UUID;
  private com.norwood.mcheli.chain.MCH_EntityChain towChainEntity;
    descriptor: Lcom/norwood/mcheli/chain/MCH_EntityChain;
  private com.norwood.mcheli.chain.MCH_EntityChain towedChainEntity;
    descriptor: Lcom/norwood/mcheli/chain/MCH_EntityChain;
  private int tickRepelling;
    descriptor: I
  private int lastUsedRopeIndex;
    descriptor: I
  private boolean isParachuting;
    descriptor: Z
  private boolean isHoveringMode;
    descriptor: Z
  private double fuelConsumption;
    descriptor: D
  private int fuelSuppliedCount;
    descriptor: I
  private int supplyAmmoWait;
    descriptor: I
  private boolean beforeSupplyAmmo;
    descriptor: Z
  private double lastLandInDistance;
    descriptor: D
  private double lastCalcLandInDistanceCount;
    descriptor: D
  private com.norwood.mcheli.aircraft.MCH_AircraftInfo acInfo;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;
  private java.lang.String commonUniqueId;
    descriptor: Ljava/lang/String;
  private int modeSwitchCooldown;
    descriptor: I
  private int despawnCount;
    descriptor: I
  private int countOnUpdate;
    descriptor: I
  private boolean dismountedUserCtrl;
    descriptor: Z
  private int lastCalcPredictedImpactPointCount;
    descriptor: I
  private net.minecraft.util.math.Vec3d lastPredictedImpactPoint;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  static final boolean $assertionsDisabled;
    descriptor: Z
  public com.norwood.mcheli.aircraft.MCH_EntityAircraft(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public static com.norwood.mcheli.aircraft.MCH_EntityAircraft getAircraft_RiddenOrControl(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;

  private static void getCollisionBoxes(net.minecraft.entity.Entity, net.minecraft.util.math.AxisAlignedBB, java.util.List<net.minecraft.util.math.AxisAlignedBB>);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;)V

  public static java.util.List<net.minecraft.util.math.AxisAlignedBB> getCollisionBoxes(net.minecraft.entity.Entity, net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;

  public static float abs(float);
    descriptor: (F)F

  public static double abs(double);
    descriptor: (D)D

  private static boolean hasIndependentMountedAim(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  private static float stepWrappedAngle(float, float, float);
    descriptor: (FFF)F

  private static float stepLinearAngle(float, float, float);
    descriptor: (FFF)F

  private static boolean hasWeaponYawControl(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  private static boolean hasExplicitWeaponPitchLimit(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  public boolean func_70112_a(double);
    descriptor: (D)Z

  protected void func_70088_a();
    descriptor: ()V

  public float getServerRoll();
    descriptor: ()F

  public float getYaw();
    descriptor: ()F

  public void setRotYaw(float);
    descriptor: (F)V

  public float getPitch();
    descriptor: ()F

  public void setRotPitch(float);
    descriptor: (F)V

  public float getRoll();
    descriptor: ()F

  public void setRotRoll(float);
    descriptor: (F)V

  public void applyOnGroundPitch(float);
    descriptor: (F)V

  public float calcRotYaw(float);
    descriptor: (F)F

  public float calcRotPitch(float);
    descriptor: (F)F

  public float calcRotRoll(float);
    descriptor: (F)F

  protected void func_70101_b(float, float);
    descriptor: (FF)V

  public boolean isInfinityAmmo(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isInfinityFuel(net.minecraft.entity.Entity, boolean);
    descriptor: (Lnet/minecraft/entity/Entity;Z)Z

  public void setCommand(java.lang.String, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Ljava/lang/String;Lnet/minecraft/entity/player/EntityPlayer;)V

  public void setCommandForce(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public java.lang.String getCommand();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getKindName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getEntityType();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getTypeName();
    descriptor: ()Ljava/lang/String;

  public void setTypeName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public abstract void changeType(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public boolean isTargetDrone();
    descriptor: ()Z

  public boolean isUAV();
    descriptor: ()Z

  public boolean isNewUAV();
    descriptor: ()Z

  public boolean isAlwaysCameraView();
    descriptor: ()Z

  public float getStealth();
    descriptor: ()F

  public com.norwood.mcheli.aircraft.MCH_AircraftInventory getGuiInventory();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;

  public double getCurrentThrottle();
    descriptor: ()D

  public void setCurrentThrottle(double);
    descriptor: (D)V

  public java.lang.String getCommonUniqueId();
    descriptor: ()Ljava/lang/String;

  public void setCommonUniqueId(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setTowChainEntity(com.norwood.mcheli.chain.MCH_EntityChain);
    descriptor: (Lcom/norwood/mcheli/chain/MCH_EntityChain;)V

  public int getDespawnCount();
    descriptor: ()I

  public void setDespawnCount(int);
    descriptor: (I)V

  public int getCountOnUpdate();
    descriptor: ()I

  public void openGui(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void openContainer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public com.norwood.mcheli.uav.IUavStation getUavStation();
    descriptor: ()Lcom/norwood/mcheli/uav/IUavStation;

  public void setUavStation(com.norwood.mcheli.uav.IUavStation);
    descriptor: (Lcom/norwood/mcheli/uav/IUavStation;)V

  public java.util.UUID getPairedStation();
    descriptor: ()Ljava/util/UUID;

  public void setPairedStation(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public boolean isCreative(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public net.minecraft.entity.Entity getRiddenByEntity();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public boolean getCommonStatus(int);
    descriptor: (I)Z

  public void setCommonStatus(int, boolean);
    descriptor: (IZ)V

  public void setCommonStatus(int, boolean, boolean);
    descriptor: (IZZ)V

  public double getThrottle();
    descriptor: ()D

  public void setThrottle(double);
    descriptor: (D)V

  public int getMaxHP();
    descriptor: ()I

  public int getHP();
    descriptor: ()I

  public int getDamageTaken();
    descriptor: ()I

  public void setDamageTaken(int);
    descriptor: (I)V

  public void destroyAircraft();
    descriptor: ()V

  public boolean isDestroyed();
    descriptor: ()Z

  public boolean isEntityRadarMounted();
    descriptor: ()Z

  public boolean canFloatWater();
    descriptor: ()Z

  public int func_70070_b();
    descriptor: ()I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$CameraPosition getCameraPosInfo();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$CameraPosition;

  public void setCameraId(int);
    descriptor: (I)V

  public boolean canSwitchCameraPos();
    descriptor: ()Z

  public int getCameraPosNum();
    descriptor: ()I

  public void onAcInfoReloaded();
    descriptor: ()V

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String);
    descriptor: (ILjava/lang/String;Ljava/lang/String;)Z

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String, net.minecraft.item.ItemStack);
    descriptor: (ILjava/lang/String;Ljava/lang/String;Lnet/minecraft/item/ItemStack;)Z

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String, net.minecraft.item.ItemStack, float);
    descriptor: (ILjava/lang/String;Ljava/lang/String;Lnet/minecraft/item/ItemStack;F)Z

  public boolean removeHardpointPayload(int);
    descriptor: (I)Z

  public int getHardpointSlot(com.norwood.mcheli.weapon.MCH_WeaponSet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;I)I

  public net.minecraft.nbt.NBTTagList getHardpointPayloads();
    descriptor: ()Lnet/minecraft/nbt/NBTTagList;

  public net.minecraft.nbt.NBTTagCompound getHardpointPayload(int);
    descriptor: (I)Lnet/minecraft/nbt/NBTTagCompound;

  private net.minecraft.nbt.NBTTagList payloadsForCurrentSide();
    descriptor: ()Lnet/minecraft/nbt/NBTTagList;

  private void syncHardpointPayloadState();
    descriptor: ()V

  public int getPayloadLoadoutRevision();
    descriptor: ()I

  public int getUnmappedPayloadCount();
    descriptor: ()I

  public boolean recoverUnmappedPayload(java.util.function.Predicate<net.minecraft.nbt.NBTTagCompound>);
    descriptor: (Ljava/util/function/Predicate;)Z

  public void selectPayloadStation(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public float getExternalPayloadMass();
    descriptor: ()F

  protected float getPayloadHandlingFactor();
    descriptor: ()F

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  private boolean shouldIgnoreDamage(net.minecraft.util.DamageSource);
    descriptor: (Lnet/minecraft/util/DamageSource;)Z

  private float calculateDamage(net.minecraft.util.DamageSource, float, float);
    descriptor: (Lnet/minecraft/util/DamageSource;FF)F

  private boolean evaluatePlayerAttack(net.minecraft.entity.player.EntityPlayer, java.lang.String, float);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;F)Z

  private void applyDamage(net.minecraft.util.DamageSource, float, java.lang.String, float);
    descriptor: (Lnet/minecraft/util/DamageSource;FLjava/lang/String;F)V

  private void handleDestruction(net.minecraft.util.DamageSource, net.minecraft.entity.Entity, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/util/DamageSource;Lnet/minecraft/entity/Entity;Ljava/lang/String;Z)V

  private void dropItemIfNeeded(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void playDamageSound();
    descriptor: ()V

  public boolean isExploded();
    descriptor: ()Z

  public void destruct();
    descriptor: ()V

  public net.minecraft.entity.item.EntityItem func_70099_a(net.minecraft.item.ItemStack, float);
    descriptor: (Lnet/minecraft/item/ItemStack;F)Lnet/minecraft/entity/item/EntityItem;

  public void setAcDataToItem(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public void getAcDataFromItem(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_70108_f(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void func_70024_g(double, double, double);
    descriptor: (DDD)V

  public void func_70016_h(double, double, double);
    descriptor: (DDD)V

  public void onFirstUpdate();
    descriptor: ()V

  public void onRidePilotFirstUpdate();
    descriptor: ()V

  public void addCurrentThrottle(double);
    descriptor: (D)V

  public boolean canMouseRot();
    descriptor: ()Z

  public boolean canUpdateYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canUpdatePitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canUpdateRoll(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isOverridePlayerYaw();
    descriptor: ()Z

  public boolean isOverridePlayerPitch();
    descriptor: ()Z

  public double getAddRotationYawLimit();
    descriptor: ()D

  public double getAddRotationPitchLimit();
    descriptor: ()D

  public double getAddRotationRollLimit();
    descriptor: ()D

  public float getYawFactor();
    descriptor: ()F

  public float getPitchFactor();
    descriptor: ()F

  public float getRollFactor();
    descriptor: ()F

  public abstract void onUpdateAngles(float);
    descriptor: (F)V

  public float getControlRotYaw(float, float, float);
    descriptor: (FFF)F

  public float getControlRotPitch(float, float, float);
    descriptor: (FFF)F

  public float getControlRotRoll(float, float, float);
    descriptor: (FFF)F

  public void setAngles(net.minecraft.entity.Entity, boolean, float, float, float, float, float, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;ZFFFFFFF)V

  private void applyQuatAngles(float, float, float, float);
    descriptor: (FFFF)V

  public void resyncOrientationFromEuler();
    descriptor: ()V

  public boolean canSwitchSearchLight(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isSearchLightON();
    descriptor: ()Z

  public void setSearchLight(boolean);
    descriptor: (Z)V

  public boolean isRadarEnabledRuntime();
    descriptor: ()Z

  public void setRadarEnabledRuntime(boolean);
    descriptor: (Z)V

  public void setRadarEnabledRuntime(boolean, boolean);
    descriptor: (ZZ)V

  public boolean isECMJammerUsing();
    descriptor: ()Z

  public void setECMJammerUsing(boolean);
    descriptor: (Z)V

  public boolean useECMJammer();
    descriptor: ()Z

  public void setMortarRadarEnabledRuntime(boolean);
    descriptor: (Z)V

  public boolean haveSearchLight();
    descriptor: ()Z

  public float getSearchLightValue(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public abstract void onUpdateAircraft();
    descriptor: ()V

  public void func_70071_h_();
    descriptor: ()V

  private void updateNoCollisionEntities();
    descriptor: ()V

  public void updateControl();
    descriptor: ()V

  public void updateRecoil(float);
    descriptor: (F)V

  private void updatePartLightHatch();
    descriptor: ()V

  public void updateExtraBoundingBox();
    descriptor: ()V

  private void carryPlayersOnExtraBoundingBoxes();
    descriptor: ()V

  private boolean isPlayerStandingOnExtraCollisionBox(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/AxisAlignedBB;)Z

  private net.minecraft.util.math.Vec3d getExtraBoundingBoxCarryDelta(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.aircraft.MCH_BoundingBox);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;)Lnet/minecraft/util/math/Vec3d;

  private boolean movePlayerByPlatformDelta(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/Vec3d;)Z

  private boolean hasMountedEntities();
    descriptor: ()Z

  private boolean hasExtraBoundingBoxTransformChanged();
    descriptor: ()Z

  private void updateExtraBoundingBoxStationaryState(boolean);
    descriptor: (Z)V

  private boolean hasPlayersInsideCachedExtraCollisionBoxes();
    descriptor: ()Z

  private void cacheExtraBoundingBoxPhysicsState(net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/util/math/AxisAlignedBB;)V

  private void invalidateExtraBoundingBoxPhysicsCache();
    descriptor: ()V

  public net.minecraft.util.math.AxisAlignedBB[] getExtraCollisionBoxesForPhysics();
    descriptor: ()[Lnet/minecraft/util/math/AxisAlignedBB;

  public void updatePartWheel();
    descriptor: ()V

  public void updatePartCrawlerTrack();
    descriptor: ()V

  public void checkServerNoMove();
    descriptor: ()V

  public boolean haveRotPart();
    descriptor: ()Z

  public void onUpdate_PartRotation();
    descriptor: ()V

  public void onRideEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getAlt(double, double, double);
    descriptor: (DDD)I

  public boolean canRepell();
    descriptor: ()Z

  private void onUpdate_Repelling();
    descriptor: ()V

  private void onUpdate_UnmountCrewRepelling();
    descriptor: ()V

  public void unmountEntityRepelling(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, int);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;I)V

  private void onUpdate_UnmountCrew();
    descriptor: ()V

  public void unmountAircraft();
    descriptor: ()V

  public boolean canUnmount(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void unmount(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public boolean canParachute(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void onUpdate_RidingEntity();
    descriptor: ()V

  public void explosionByCrash(double);
    descriptor: (D)V

  public void onUpdate_CollisionGroundDamage();
    descriptor: ()V

  public float getGiveDamageRot();
    descriptor: ()F

  public void applyServerPositionAndRotation();
    descriptor: ()V

  protected void autoRepair();
    descriptor: ()V

  public boolean repair(int);
    descriptor: (I)Z

  public void repairOtherAircraft();
    descriptor: ()V

  protected void regenerationMob();
    descriptor: ()V

  public double getWaterDepth();
    descriptor: ()D

  public boolean canSupply();
    descriptor: ()Z

  public int getFuel();
    descriptor: ()I

  public void setFuel(int);
    descriptor: (I)V

  public net.minecraftforge.fluids.FluidStack getFuelStack();
    descriptor: ()Lnet/minecraftforge/fluids/FluidStack;

  public net.minecraftforge.fluids.Fluid getFuelFluid();
    descriptor: ()Lnet/minecraftforge/fluids/Fluid;

  public java.lang.String getFuelType();
    descriptor: ()Ljava/lang/String;

  public void setFuelType(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setFuelType(net.minecraftforge.fluids.Fluid);
    descriptor: (Lnet/minecraftforge/fluids/Fluid;)V

  public float getFuelPercentage();
    descriptor: ()F

  public boolean canUseFuel(boolean);
    descriptor: (Z)Z

  public boolean canUseFuel();
    descriptor: ()Z

  public int getMaxFuel();
    descriptor: ()I

  public boolean isElectric();
    descriptor: ()Z

  public boolean allowBattery();
    descriptor: ()Z

  public int addEnergy(int, boolean);
    descriptor: (IZ)I

  public int extractEnergy(int, boolean);
    descriptor: (IZ)I

  public void supplyFuel();
    descriptor: ()V

  public boolean canAcceptFuel(net.minecraftforge.fluids.Fluid);
    descriptor: (Lnet/minecraftforge/fluids/Fluid;)Z

  public void updateFuel();
    descriptor: ()V

  private void handleItemFuelRefuel(com.norwood.mcheli.aircraft.MCH_AircraftInventory, net.minecraft.item.ItemStack, int, int);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;Lnet/minecraft/item/ItemStack;II)V

  private void triggerRefuelCriteria();
    descriptor: ()V

  private boolean manageOutputSlot(com.norwood.mcheli.aircraft.MCH_AircraftInventory, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z

  private void updateElectricBattery();
    descriptor: ()V

  public void dumpFuel();
    descriptor: ()V

  public float getFuelConsumptionFactor();
    descriptor: ()F

  public void updateSupplyAmmo();
    descriptor: ()V

  public void supplyAmmo(int);
    descriptor: (I)V

  public void supplyAmmo(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)V

  public void supplyAmmoToOtherAircraft();
    descriptor: ()V

  public boolean canPlayerSupplyAmmo(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Z

  public boolean canPlayerSupplyAmmo(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  public java.util.List<net.minecraft.item.ItemStack> getMissingAmmo(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Ljava/util/List;

  public java.lang.String getTextureName();
    descriptor: ()Ljava/lang/String;

  public void setTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void switchNextTextureName();
    descriptor: ()V

  public void zoomCamera();
    descriptor: ()V

  public int getZoomMax();
    descriptor: ()I

  public boolean canZoom();
    descriptor: ()Z

  public boolean canSwitchCameraMode();
    descriptor: ()Z

  public boolean canSwitchCameraMode(int);
    descriptor: (I)Z

  public int getCameraMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)I

  public void switchCameraMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void switchCameraMode(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)V

  public void updateCameraViewers();
    descriptor: ()V

  public void updateRadar(int);
    descriptor: (I)V

  public void initRadar();
    descriptor: ()V

  public java.util.ArrayList<com.norwood.mcheli.MCH_Vector2> getRadarEntityList();
    descriptor: ()Ljava/util/ArrayList;

  public java.util.ArrayList<com.norwood.mcheli.MCH_Vector2> getRadarEnemyList();
    descriptor: ()Ljava/util/ArrayList;

  public void func_70091_d(net.minecraft.entity.MoverType, double, double, double);
    descriptor: (Lnet/minecraft/entity/MoverType;DDD)V

  protected void onUpdate_updateBlock();
    descriptor: ()V

  public void onUpdate_ParticleSmoke();
    descriptor: ()V

  protected void onUpdate_ParticleSandCloud(boolean);
    descriptor: (Z)V

  protected boolean func_70041_e_();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB func_70114_g(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/AxisAlignedBB;

  public net.minecraft.util.math.AxisAlignedBB func_70046_E();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public double func_70042_X();
    descriptor: ()D

  public float getShadowSize();
    descriptor: ()F

  public boolean func_70067_L();
    descriptor: ()Z

  public boolean useFlare(int);
    descriptor: (I)Z

  public int getCurrentFlareType();
    descriptor: ()I

  public void nextFlareType();
    descriptor: ()V

  public boolean canUseFlare();
    descriptor: ()Z

  public boolean isFlarePreparation();
    descriptor: ()Z

  public boolean isFlareUsing();
    descriptor: ()Z

  public int getFlareTick();
    descriptor: ()I

  public boolean haveFlare();
    descriptor: ()Z

  public com.norwood.mcheli.aircraft.MCH_EntitySeat[] getSeats();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public int getSeatIdByEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public com.norwood.mcheli.aircraft.MCH_EntitySeat getSeatByEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public net.minecraft.entity.Entity getEntityBySeatId(int);
    descriptor: (I)Lnet/minecraft/entity/Entity;

  public net.minecraft.entity.player.EntityPlayer getEntityByWeaponId(int);
    descriptor: (I)Lnet/minecraft/entity/player/EntityPlayer;

  public net.minecraft.entity.Entity getWeaponUserByWeaponName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lnet/minecraft/entity/Entity;

  protected void newSeats(int);
    descriptor: (I)V

  public com.norwood.mcheli.aircraft.MCH_EntitySeat getSeat(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public void setSeat(int, com.norwood.mcheli.aircraft.MCH_EntitySeat);
    descriptor: (ILcom/norwood/mcheli/aircraft/MCH_EntitySeat;)V

  public boolean isValidSeatID(int);
    descriptor: (I)Z

  public void updateHitBoxPosition();
    descriptor: ()V

  public void updateSeatsPosition(double, double, double, boolean);
    descriptor: (DDDZ)V

  public int getClientPositionDelayCorrection();
    descriptor: ()I

  public void func_180426_a(double, double, double, float, float, int, boolean);
    descriptor: (DDDFFIZ)V

  public void updateRiderPosition(net.minecraft.entity.Entity, double, double, double);
    descriptor: (Lnet/minecraft/entity/Entity;DDD)V

  public void func_184232_k(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public net.minecraft.util.math.Vec3d calcOnTurretPos(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public boolean supportsDetachedTurretAim();
    descriptor: ()Z

  public void setDetachedWeaponAim(float, float);
    descriptor: (FF)V

  public void setDetachedWeaponAim(float, float, float, float);
    descriptor: (FFFF)V

  public void clearDetachedWeaponAim();
    descriptor: ()V

  public void setPacketWeaponUserAim(net.minecraft.entity.Entity, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;FF)V

  public void clearPacketWeaponUserAim();
    descriptor: ()V

  public float getPrevDetachedWeaponAimYaw();
    descriptor: ()F

  public float getPrevDetachedWeaponAimPitch();
    descriptor: ()F

  private boolean usesPacketWeaponUserAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private boolean usesDetachedWeaponAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public float getWeaponUserYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getWeaponUserYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getWeaponUserPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getWeaponUserPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getCurrentWeaponShotYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getCurrentWeaponShotYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getCurrentWeaponShotPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getCurrentWeaponShotPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float[] getCurrentWeaponShotDir(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)[F

  public float[] getCurrentWeaponShotDir(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)[F

  public net.minecraft.util.math.Vec3d getPredictedImpactPoint(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getCurrentMountedWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public boolean hasIndependentMountedAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean hasAnyIndependentMountedWeapon();
    descriptor: ()Z

  public float getCurrentWeaponRotationSpeed(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public net.minecraft.util.math.Vec3d getCurrentWeaponShotPos(net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getCurrentWeaponShotPos(net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;F)Lnet/minecraft/util/math/Vec3d;

  private float getWeaponRotationSpeed(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)F

  private float getWeaponRotationStep(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)F

  public void setupAllRiderRenderPosition(float, net.minecraft.entity.player.EntityPlayer);
    descriptor: (FLnet/minecraft/entity/player/EntityPlayer;)V

  public net.minecraft.util.math.Vec3d getTransformedPosition(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double);
    descriptor: (DDD)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double, double, double, double);
    descriptor: (DDDDDD)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double, double, double, double, boolean);
    descriptor: (DDDDDDZ)Lnet/minecraft/util/math/Vec3d;

  private float getRotSeatYaw();
    descriptor: ()F

  private net.minecraft.util.math.Vec3d getRotSeatTransformedOffset(net.minecraft.util.math.Vec3d, float);
    descriptor: (Lnet/minecraft/util/math/Vec3d;F)Lnet/minecraft/util/math/Vec3d;

  protected com.norwood.mcheli.aircraft.MCH_SeatInfo[] getSeatsInfo();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  protected void setSeatsInfo(com.norwood.mcheli.aircraft.MCH_SeatInfo[]);
    descriptor: ([Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)V

  public com.norwood.mcheli.aircraft.MCH_SeatInfo getSeatInfo(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  public com.norwood.mcheli.aircraft.MCH_SeatInfo getSeatInfo(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  public int getSeatNum();
    descriptor: ()I

  protected void newSeatsPos();
    descriptor: ()V

  public void createSeats(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public boolean interactFirstSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void onMountPlayerSeat(com.norwood.mcheli.aircraft.MCH_EntitySeat, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;Lnet/minecraft/entity/Entity;)V

  public com.norwood.mcheli.weapon.MCH_WeaponInfo getWeaponInfoById(int);
    descriptor: (I)Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;

  public abstract boolean canMountWithNearEmptyMinecart();
    descriptor: ()Z

  protected void mountWithNearEmptyMinecart();
    descriptor: ()V

  public boolean isRidePlayer();
    descriptor: ()Z

  public void onUnmountPlayerSeat(com.norwood.mcheli.aircraft.MCH_EntitySeat, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;Lnet/minecraft/entity/Entity;)V

  public boolean isCreatedSeats();
    descriptor: ()Z

  public void onUpdate_Seats();
    descriptor: ()V

  public void searchSeat();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public void setDead(boolean);
    descriptor: (Z)V

  public void unmountEntity();
    descriptor: ()V

  public net.minecraft.entity.Entity func_184187_bx();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public void startUnmountCrew();
    descriptor: ()V

  public void stopUnmountCrew();
    descriptor: ()V

  public void unmountCrew();
    descriptor: ()V

  public boolean isRepelling();
    descriptor: ()Z

  public void setRepellingStat(boolean);
    descriptor: (Z)V

  public net.minecraft.util.math.Vec3d getRopePos(int);
    descriptor: (I)Lnet/minecraft/util/math/Vec3d;

  private void startRepelling();
    descriptor: ()V

  private void stopRepelling();
    descriptor: ()V

  public boolean canStartRepelling();
    descriptor: ()Z

  public boolean unmountCrew(boolean);
    descriptor: (Z)Z

  protected net.minecraft.util.math.Vec3d getUnmountPos(com.norwood.mcheli.aircraft.MCH_SeatInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)Lnet/minecraft/util/math/Vec3d;

  public void setUnmountPosition(net.minecraft.entity.Entity, com.norwood.mcheli.aircraft.MCH_SeatInfo);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)V

  public void unmountEntityFromSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void ejectSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void ejectSeatSub(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public boolean canEjectSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public int getNumEjectionSeat();
    descriptor: ()I

  public void mountMobToSeats();
    descriptor: ()V

  public void mountEntityToRack();
    descriptor: ()V

  public void unmountEntityFromRack();
    descriptor: ()V

  public void dropEntityParachute(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void rideRack();
    descriptor: ()V

  public boolean canPutToRack();
    descriptor: ()Z

  public boolean canDownFromRack();
    descriptor: ()Z

  public void checkRideRack();
    descriptor: ()V

  public boolean canRideRack();
    descriptor: ()Z

  public boolean canRideAircraft(com.norwood.mcheli.aircraft.MCH_EntityAircraft, int, com.norwood.mcheli.aircraft.MCH_SeatRackInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;ILcom/norwood/mcheli/aircraft/MCH_SeatRackInfo;)Z

  private boolean checkNestedRiders();
    descriptor: ()Z

  public boolean isMountedEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public net.minecraft.entity.player.EntityPlayer getFirstMountPlayer();
    descriptor: ()Lnet/minecraft/entity/player/EntityPlayer;

  public boolean isMountedSameTeamEntity(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)Z

  public boolean isMountedEntity(int);
    descriptor: (I)Z

  public void onInteractFirst(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean notOnSameTeam(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean processInitialInteract(net.minecraft.entity.player.EntityPlayer, boolean, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ZLnet/minecraft/util/EnumHand;)Z

  public boolean func_184230_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  public boolean canRideSeatOrRack(int, net.minecraft.entity.Entity);
    descriptor: (ILnet/minecraft/entity/Entity;)Z

  public void updateClientSettings(int);
    descriptor: (I)V

  public boolean canLockEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void switchNextSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void switchPrevSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public net.minecraft.entity.Entity[] func_70021_al();
    descriptor: ()[Lnet/minecraft/entity/Entity;

  public float getSoundVolume();
    descriptor: ()F

  public float getSoundPitch();
    descriptor: ()F

  public abstract java.lang.String getDefaultSoundName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getSoundName();
    descriptor: ()Ljava/lang/String;

  public boolean isSkipNormalRender();
    descriptor: ()Z

  public boolean isRenderBullet(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z

  public boolean isCameraView(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void updateCamera(double, double, double);
    descriptor: (DDD)V

  public void updateCameraRotate(float, float);
    descriptor: (FF)V

  public void updatePartCameraRotate();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_EntityTvMissile getTVMissile();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;

  public void setTVMissile(com.norwood.mcheli.weapon.MCH_EntityTvMissile);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;)V

  public com.norwood.mcheli.weapon.MCH_WeaponSet[] createWeapon(int);
    descriptor: (I)[Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void switchWeapon(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public void updateWeaponID(int, int);
    descriptor: (II)V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getWeaponByName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void reloadAllWeapon();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getFirstSeatWeapon();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void initCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void initPilotWeapon();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public com.norwood.mcheli.weapon.MCH_WeaponSet getWeapon(int);
    descriptor: (I)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public int getWeaponIDBySeatID(int);
    descriptor: (I)I

  public double getLandInDistance(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)D

  public boolean useCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean prepareCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean useCurrentWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  public boolean useDefenseWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  private boolean useAssignedWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  public void switchCurrentWeaponMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getWeaponNum();
    descriptor: ()I

  public int getCurrentWeaponID(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public int getNextWeaponID(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  public int getWeaponSeatID(com.norwood.mcheli.weapon.MCH_WeaponInfo, com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)I

  public boolean isMissileCameraMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilotReloading();
    descriptor: ()Z

  public int getUsedWeaponStat();
    descriptor: ()I

  public boolean isWeaponOnCooldown(com.norwood.mcheli.weapon.MCH_WeaponSet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;I)Z

  public void updateWeapons();
    descriptor: ()V

  public void updateWeaponsRotation();
    descriptor: ()V

  private float getWeaponMinPitch(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)F

  private float getWeaponMaxPitch(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)F

  private void spawnParticleMuzzleFlash(net.minecraft.world.World, com.norwood.mcheli.weapon.MCH_WeaponInfo, double, double, double, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/world/World;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;DDDLnet/minecraft/util/math/Vec3d;)V

  private void updateWeaponBay();
    descriptor: ()V

  public int getMaxHitStatus();
    descriptor: ()I

  public void hitBullet();
    descriptor: ()V

  public void initRotationYaw(float);
    descriptor: (F)V

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo getAcInfo();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;

  public void setAcInfo(com.norwood.mcheli.aircraft.MCH_AircraftInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;)V

  public abstract net.minecraft.item.Item getItem();
    descriptor: ()Lnet/minecraft/item/Item;

  public com.norwood.mcheli.aircraft.MCH_BoundingBox[] createExtraBoundingBox();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;

  private java.lang.String buildERAStateString();
    descriptor: ()Ljava/lang/String;

  private void applyERAStateString(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  private void syncERAStateWatcher(boolean);
    descriptor: (Z)V

  private void updateERAStateFromWatcher();
    descriptor: ()V

  public void recoverERAByMaintenance();
    descriptor: ()V

  public net.minecraft.entity.Entity[] createParts();
    descriptor: ()[Lnet/minecraft/entity/Entity;

  public void updateUAV();
    descriptor: ()V

  private void updateClientUavStation();
    descriptor: ()V

  public int getUavControlRange();
    descriptor: ()I

  public double getUavSignalStrength();
    descriptor: ()D

  private void updateServerUavStation();
    descriptor: ()V

  public void switchGunnerMode(boolean);
    descriptor: (Z)V

  public boolean canSwitchGunnerMode();
    descriptor: ()Z

  public boolean canSwitchGunnerModeOtherSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void switchGunnerModeOtherSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void switchHoveringMode(boolean);
    descriptor: (Z)V

  public boolean canSwitchHoveringMode();
    descriptor: ()Z

  public boolean isHovering();
    descriptor: ()Z

  public boolean getIsGunnerMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilot(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilotOrControlOperator(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canSwitchFreeLook();
    descriptor: ()Z

  public boolean isFreeLookMode();
    descriptor: ()Z

  public void switchFreeLookMode(boolean);
    descriptor: (Z)V

  public void switchFreeLookModeClient(boolean);
    descriptor: (Z)V

  public boolean canSwitchGunnerFreeLook(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isGunnerLookMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void switchGunnerFreeLookMode(boolean);
    descriptor: (Z)V

  public void switchGunnerFreeLookMode();
    descriptor: ()V

  public void updateParts(int);
    descriptor: (I)V

  public float getUnfoldLandingGearThrottle();
    descriptor: ()F

  private int getPartStatus();
    descriptor: ()I

  private void setPartStatus(int);
    descriptor: (I)V

  protected void initPartRotation(float, float);
    descriptor: (FF)V

  public int getLastPartStatusMask();
    descriptor: ()I

  protected com.norwood.mcheli.aircraft.MCH_EntityAircraft$WeaponBay[] createWeaponBays();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft$WeaponBay;

  protected com.norwood.mcheli.aircraft.MCH_Parts createHatch();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public boolean haveHatch();
    descriptor: ()Z

  public boolean canUnfoldHatch();
    descriptor: ()Z

  public boolean canFoldHatch();
    descriptor: ()Z

  public void foldHatch(boolean);
    descriptor: (Z)V

  public void foldHatch(boolean, boolean);
    descriptor: (ZZ)V

  public float getHatchRotation();
    descriptor: ()F

  public float getPrevHatchRotation();
    descriptor: ()F

  public void foldLandingGear();
    descriptor: ()V

  public void unfoldLandingGear();
    descriptor: ()V

  public boolean canFoldLandingGear();
    descriptor: ()Z

  public boolean canUnfoldLandingGear();
    descriptor: ()Z

  public boolean isLandingGearFolded();
    descriptor: ()Z

  protected com.norwood.mcheli.aircraft.MCH_Parts createLandingGear();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public float getLandingGearRotation();
    descriptor: ()F

  public float getPrevLandingGearRotation();
    descriptor: ()F

  public int getVtolMode();
    descriptor: ()I

  public void openCanopy();
    descriptor: ()V

  public void openCanopy_EjectSeat();
    descriptor: ()V

  public void closeCanopy();
    descriptor: ()V

  public boolean getCanopyStat();
    descriptor: ()Z

  public boolean isCanopyClose();
    descriptor: ()Z

  public float getCanopyRotation();
    descriptor: ()F

  public float getPrevCanopyRotation();
    descriptor: ()F

  protected com.norwood.mcheli.aircraft.MCH_Parts createCanopy();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public boolean hasBrake();
    descriptor: ()Z

  public boolean getBrake();
    descriptor: ()Z

  public void setBrake(boolean);
    descriptor: (Z)V

  public boolean getGunnerStatus();
    descriptor: ()Z

  public void setGunnerStatus(boolean);
    descriptor: (Z)V

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_145818_k_();
    descriptor: ()Z

  public com.norwood.mcheli.chain.MCH_EntityChain getTowChainEntity();
    descriptor: ()Lcom/norwood/mcheli/chain/MCH_EntityChain;

  public com.norwood.mcheli.chain.MCH_EntityChain getTowedChainEntity();
    descriptor: ()Lcom/norwood/mcheli/chain/MCH_EntityChain;

  public void func_174826_a(net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/util/math/AxisAlignedBB;)V

  public double getX();
    descriptor: ()D

  public double getY();
    descriptor: ()D

  public double getZ();
    descriptor: ()D

  public net.minecraft.entity.Entity getEntity();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public java.lang.String getNameOnMyRadar(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Ljava/lang/String;

  public java.lang.String getNameOnMyRadar(com.norwood.mcheli.EntityInfo);
    descriptor: (Lcom/norwood/mcheli/EntityInfo;)Ljava/lang/String;

  public boolean isSmallUAV();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB func_184177_bl();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  private boolean hasFluidTank();
    descriptor: ()Z

  public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Z

  public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Ljava/lang/Object;

  public net.minecraftforge.fluids.capability.IFluidTankProperties[] getTankProperties();
    descriptor: ()[Lnet/minecraftforge/fluids/capability/IFluidTankProperties;

  public int fill(net.minecraftforge.fluids.FluidStack, boolean);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;Z)I

  public net.minecraftforge.fluids.FluidStack drain(net.minecraftforge.fluids.FluidStack, boolean);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;Z)Lnet/minecraftforge/fluids/FluidStack;

  public boolean canUseChaff();
    descriptor: ()Z

  public boolean useChaff();
    descriptor: ()Z

  public boolean isChaffUsing();
    descriptor: ()Z

  public boolean useAPS();
    descriptor: ()Z

  public boolean canUseAPS();
    descriptor: ()Z

  public boolean haveAPS();
    descriptor: ()Z

  public com.cleanroommc.modularui.screen.ModularPanel buildUI(com.norwood.mcheli.factories.AircraftGuiData, com.cleanroommc.modularui.value.sync.PanelSyncManager, com.cleanroommc.modularui.screen.UISettings);
    descriptor: (Lcom/norwood/mcheli/factories/AircraftGuiData;Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;Lcom/cleanroommc/modularui/screen/UISettings;)Lcom/cleanroommc/modularui/screen/ModularPanel;

  public com.cleanroommc.modularui.screen.ModularScreen createScreen(com.norwood.mcheli.factories.AircraftGuiData, com.cleanroommc.modularui.screen.ModularPanel);
    descriptor: (Lcom/norwood/mcheli/factories/AircraftGuiData;Lcom/cleanroommc/modularui/screen/ModularPanel;)Lcom/cleanroommc/modularui/screen/ModularScreen;

  public net.minecraftforge.fluids.FluidStack drain(int, boolean);
    descriptor: (IZ)Lnet/minecraftforge/fluids/FluidStack;

  public void resetAirburstDistance(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponBase);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponBase;)V

  public void manualReloadForPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getTranslationKey();
    descriptor: ()Ljava/lang/String;

  public double getCurrentSpeed();
    descriptor: ()D

  public java.lang.String getNameOnOtherRadar(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Ljava/lang/String;

  public float getLastRiderYaw();
    descriptor: ()F

  public float getPrevLastRiderYaw();
    descriptor: ()F

  public float getLastRiderPitch();
    descriptor: ()F

  public float getPrevLastRiderPitch();
    descriptor: ()F

  public com.norwood.mcheli.weapon.MCH_WeaponSet[] getWeapons();
    descriptor: ()[Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public int getHitStatus();
    descriptor: ()I

  public double getPrevCurrentThrottle();
    descriptor: ()D

  public int getRadarRotate();
    descriptor: ()I

  public int getCameraId();
    descriptor: ()I

  public boolean isDetachedWeaponAimActive();
    descriptor: ()Z

  public float getDetachedWeaponAimYaw();
    descriptor: ()F

  public float getDetachedWeaponAimPitch();
    descriptor: ()F

  public void setTowedChainEntity(com.norwood.mcheli.chain.MCH_EntityChain);
    descriptor: (Lcom/norwood/mcheli/chain/MCH_EntityChain;)V

  public boolean isHoveringMode();
    descriptor: ()Z

  public void setModeSwitchCooldown(int);
    descriptor: (I)V

  public int getModeSwitchCooldown();
    descriptor: ()I

  public com.cleanroommc.modularui.screen.ModularPanel buildUI(com.cleanroommc.modularui.factory.GuiData, com.cleanroommc.modularui.value.sync.PanelSyncManager, com.cleanroommc.modularui.screen.UISettings);
    descriptor: (Lcom/cleanroommc/modularui/factory/GuiData;Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;Lcom/cleanroommc/modularui/screen/UISettings;)Lcom/cleanroommc/modularui/screen/ModularPanel;

  public com.cleanroommc.modularui.screen.ModularScreen createScreen(com.cleanroommc.modularui.factory.GuiData, com.cleanroommc.modularui.screen.ModularPanel);
    descriptor: (Lcom/cleanroommc/modularui/factory/GuiData;Lcom/cleanroommc/modularui/screen/ModularPanel;)Lcom/cleanroommc/modularui/screen/ModularScreen;

  private boolean lambda$updateFuel$0(net.minecraftforge.fluids.capability.IFluidTankProperties);
    descriptor: (Lnet/minecraftforge/fluids/capability/IFluidTankProperties;)Z

  private static boolean lambda$updateNoCollisionEntities$1(java.lang.Integer);
    descriptor: (Ljava/lang/Integer;)Z

  private java.lang.Integer lambda$updateNoCollisionEntities$0(net.minecraft.entity.Entity, java.lang.Integer);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/lang/Integer;)Ljava/lang/Integer;

  static {};
    descriptor: ()V

  private static int jvmdowngrader$switch$getNameOnMyRadar$0(com.norwood.mcheli.RadarType, int);
    descriptor: (Lcom/norwood/mcheli/RadarType;I)I

  private static java.lang.String jvmdowngrader$concat$$init$$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$unmount$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$setSeat$1(int, boolean, boolean);
    descriptor: (IZZ)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$mountWithNearEmptyMinecart$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$setDead$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$unmountEntity$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$switchWeapon$1(int, int);
    descriptor: (II)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$updateWeaponID$1(int, int);
    descriptor: (II)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$initCurrentWeapon$1(int);
    descriptor: (I)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$getTranslationKey$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$jvmdowngrader$switch$getNameOnMyRadar$0$1(int, int);
    descriptor: (II)Ljava/lang/String;
}
Compiled from "MCH_EntityBaseBullet.java"
public abstract class com.norwood.mcheli.weapon.MCH_EntityBaseBullet extends com.norwood.mcheli.wrapper.W_Entity {
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> TARGET_ID;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> INFO_NAME;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> BULLET_MODEL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private net.minecraft.util.math.Vec3d standaloneDesignation;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Byte> BOMBLET_FLAG;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  public net.minecraft.entity.Entity shootingEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public net.minecraft.entity.Entity shootingAircraft;
    descriptor: Lnet/minecraft/entity/Entity;
  public int explosionPower;
    descriptor: I
  public int explosionPowerInWater;
    descriptor: I
  public double acceleration;
    descriptor: D
  public double accelerationFactor;
    descriptor: D
  public net.minecraft.entity.Entity targetEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public int piercing;
    descriptor: I
  public int delayFuse;
    descriptor: I
  public int sprinkleTime;
    descriptor: I
  public byte isBomblet;
    descriptor: B
  public double prevPosX2;
    descriptor: D
  public double prevPosY2;
    descriptor: D
  public double prevPosZ2;
    descriptor: D
  public double prevMotionX;
    descriptor: D
  public double prevMotionY;
    descriptor: D
  public double prevMotionZ;
    descriptor: D
  public boolean antiFlareUse;
    descriptor: Z
  public int antiFlareTick;
    descriptor: I
  public int numLockedChaff;
    descriptor: I
  public int airburstDist;
    descriptor: I
  boolean doingTopAttack;
    descriptor: Z
  boolean speedAddedFromAircraft;
    descriptor: Z
  private int countOnUpdate;
    descriptor: I
  private int power;
    descriptor: I
  private com.norwood.mcheli.weapon.MCH_WeaponInfo weaponInfo;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;
  private com.norwood.mcheli.weapon.MCH_BulletModel model;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_BulletModel;
  private double airburstTravelled;
    descriptor: D
  private boolean airburstTriggered;
    descriptor: Z
  private boolean aheadTriggered;
    descriptor: Z
  private int spawnedBulletNum;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_EntityBaseBullet(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public com.norwood.mcheli.weapon.MCH_EntityBaseBullet(net.minecraft.world.World, double, double, double, double, double, double, float, float, double);
    descriptor: (Lnet/minecraft/world/World;DDDDDDFFD)V

  public boolean isChunkLoadingEnabled();
    descriptor: ()Z

  public void func_70012_b(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void func_70080_a(double, double, double, float, float);
    descriptor: (DDDFF)V

  protected void func_70101_b(float, float);
    descriptor: (FF)V

  public void func_180426_a(double, double, double, float, float, int, boolean);
    descriptor: (DDDFFIZ)V

  protected void func_70088_a();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public void setName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public com.norwood.mcheli.weapon.MCH_WeaponInfo getInfo();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;

  public void onSetWeasponInfo();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public void setBomblet();
    descriptor: ()V

  public byte getBomblet();
    descriptor: ()B

  public void setTargetEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getTargetEntityID();
    descriptor: ()I

  public com.norwood.mcheli.weapon.MCH_BulletModel getBulletModel();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_BulletModel;

  public abstract com.norwood.mcheli.weapon.MCH_BulletModel getDefaultBulletModel();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_BulletModel;

  void setStandaloneFlight(java.lang.String, net.minecraft.util.math.Vec3d);
    descriptor: (Ljava/lang/String;Lnet/minecraft/util/math/Vec3d;)V

  boolean isStandaloneFlight();
    descriptor: ()Z

  public void sprinkleBomblet();
    descriptor: ()V

  public void spawnParticle(java.lang.String, int, float);
    descriptor: (Ljava/lang/String;IF)V

  public void clearCountOnUpdate();
    descriptor: ()V

  public boolean func_70112_a(double);
    descriptor: (D)Z

  public void setParameterFromWeapon(com.norwood.mcheli.weapon.MCH_WeaponBase, net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponBase;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  public void setParameterFromWeapon(com.norwood.mcheli.weapon.MCH_EntityBaseBullet, net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityBaseBullet;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  public void setAirburstDist(int);
    descriptor: (I)V

  public void setMotion(double, double, double);
    descriptor: (DDD)V

  public boolean usingFlareOfTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void guidanceToTarget(double, double, double);
    descriptor: (DDD)V

  public void guidanceToTarget(double, double, double, float);
    descriptor: (DDDF)V

  protected void guidanceToTarget(double, double, double, float, net.minecraft.entity.Entity);
    descriptor: (DDDFLnet/minecraft/entity/Entity;)V

  public boolean checkValid();
    descriptor: ()Z

  public float getGravity();
    descriptor: ()F

  public float getGravityInWater();
    descriptor: ()F

  public void func_70071_h_();
    descriptor: ()V

  private void onUpdateAirburst();
    descriptor: ()V

  private void onUpdateProximityFuse();
    descriptor: ()V

  private void onUpdateSpreader();
    descriptor: ()V

  public void updateSplash();
    descriptor: ()V

  public void onUpdateTimeout();
    descriptor: ()V

  public void onUpdateBomblet();
    descriptor: ()V

  public void boundBullet(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)V

  protected void onUpdateCollided();
    descriptor: ()V

  public boolean canBeCollidedEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void notifyHitBullet();
    descriptor: ()V

  public void spawnBlockPar(net.minecraft.util.math.RayTraceResult, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/BlockPos;)V

  protected void onImpact(net.minecraft.util.math.RayTraceResult, float);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;F)V

  public void spawnIronCurtainParticle(net.minecraft.util.math.RayTraceResult, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/BlockPos;)V

  public void onImpactEntity(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  public void newFAExplosion(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void newExplosion(double, double, double, float, float, boolean);
    descriptor: (DDDFFZ)V

  public void newExplosion(double, double, double, float, float, float, float, boolean);
    descriptor: (DDDFFFFZ)V

  public void playExplosionSound();
    descriptor: ()V

  private void processHBMExplosion(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public boolean func_70067_L();
    descriptor: ()Z

  public float func_70111_Y();
    descriptor: ()F

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  public float getShadowSize();
    descriptor: ()F

  public float func_70013_c();
    descriptor: ()F

  public int func_70070_b();
    descriptor: ()I

  protected void scanForTargets();
    descriptor: ()V

  public void clientSetTargetEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private boolean isFriendlyFire(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private double handleChaff(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)D

  private boolean isValidAATarget(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z

  private boolean isValidATTarget(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z

  private double calculateAngle(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;)D

  public int getCountOnUpdate();
    descriptor: ()I

  public int getPower();
    descriptor: ()I

  public void setPower(int);
    descriptor: (I)V

  static {};
    descriptor: ()V

  private static int jvmdowngrader$switch$canBeCollidedEntity$0(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private static int jvmdowngrader$switch$scanForTargets$0(com.norwood.mcheli.weapon.MCH_EntityBaseBullet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityBaseBullet;I)I

  private static java.lang.String jvmdowngrader$concat$setTargetEntity$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$onUpdate$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$onImpactEntity$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$jvmdowngrader$switch$canBeCollidedEntity$0$1(int, int);
    descriptor: (II)Ljava/lang/String;
}
Compiled from "WingmanTickHandler.java"
public class com.norwood.mcheli.wingman.handler.WingmanTickHandler {
  private static final double ARRIVAL_THRESHOLD;
    descriptor: D
  private static final double HOLD_THRESHOLD;
    descriptor: D
  private static final double LEADER_STOP_SPEED;
    descriptor: D
  private static final double AUTO_ATTACK_RANGE;
    descriptor: D
  private static final int POST_FIRE_ESCAPE_TICKS;
    descriptor: I
  private static final float MAX_YAW_RATE_PLANE;
    descriptor: F
  private static final float MAX_YAW_RATE_HELI;
    descriptor: F
  private static final float MAX_PITCH_RATE;
    descriptor: F
  private static final float MAX_ROLL_RATE;
    descriptor: F
  private static final float MAX_PITCH_UP;
    descriptor: F
  private static final float MAX_PITCH_DOWN;
    descriptor: F
  private final java.util.Map<java.util.UUID, java.lang.Integer> fireCooldowns;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.util.UUID, java.lang.Integer> postFireEscape;
    descriptor: Ljava/util/Map;
  private int boostDebugTick;
    descriptor: I
  private static final java.util.Set<java.util.UUID> enemyLoggedSet;
    descriptor: Ljava/util/Set;
  private static final double THROTTLE_BLEND_FAR;
    descriptor: D
  private static final double THROTTLE_BLEND_NEAR;
    descriptor: D
  private static final double BOOST_LEADER_MULT;
    descriptor: D
  private static final double BOOST_DIST_ON;
    descriptor: D
  private static final double BOOST_DIST_OFF;
    descriptor: D
  private static final double TAXI_SPEED;
    descriptor: D
  public com.norwood.mcheli.wingman.handler.WingmanTickHandler();
    descriptor: ()V

  private static double standoffForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static double altOffsetForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static double fireRangeForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static int fireCooldownForType(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public void onWorldTickStart(net.minecraftforge.fml.common.gameevent.TickEvent$WorldTickEvent);
    descriptor: (Lnet/minecraftforge/fml/common/gameevent/TickEvent$WorldTickEvent;)V

  private void steerToTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  private void applySiblingRepulsion(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;FF)V

  private static boolean isFixedGunWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public void onWorldTickEnd(net.minecraftforge.fml.common.gameevent.TickEvent$WorldTickEvent);
    descriptor: (Lnet/minecraftforge/fml/common/gameevent/TickEvent$WorldTickEvent;)V

  private double[] computeMoveTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] applyLeaderClearance(double[], net.minecraft.entity.Entity);
    descriptor: ([DLnet/minecraft/entity/Entity;)[D

  private double[] computeAimTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeOrbitTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeApproachTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeOverflyTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private static boolean isOrbitFireWeapon(java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Z)Z

  private static boolean isBombWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  private double[] formationPos(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)[D

  private net.minecraft.entity.Entity resolveTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)Lnet/minecraft/entity/Entity;

  private static boolean isEnemy(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z

  private net.minecraft.entity.Entity findNearestHostile(net.minecraft.entity.Entity, double, java.util.Set<java.util.UUID>, java.util.List<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/entity/Entity;DLjava/util/Set;Ljava/util/List;)Lnet/minecraft/entity/Entity;

  private java.util.List<net.minecraft.entity.Entity> getSiblings(java.util.UUID, net.minecraft.entity.Entity, net.minecraft.world.World);
    descriptor: (Ljava/util/UUID;Lnet/minecraft/entity/Entity;Lnet/minecraft/world/World;)Ljava/util/List;

  private java.util.Set<java.util.UUID> getTargetedUUIDs(java.util.UUID, net.minecraft.entity.Entity);
    descriptor: (Ljava/util/UUID;Lnet/minecraft/entity/Entity;)Ljava/util/Set;

  private void tryFire(net.minecraft.entity.Entity, net.minecraft.entity.Entity, net.minecraft.entity.Entity, float, float, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;FFLjava/lang/String;)V

  private static boolean isHeavyWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  private com.norwood.mcheli.weapon.MCH_WeaponSet pickWeapon(com.norwood.mcheli.weapon.MCH_WeaponSet[], java.lang.String, boolean);
    descriptor: ([Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;Z)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  private java.lang.String resolveWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Ljava/lang/String;

  private boolean matchesWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Z

  private void maintainEngineAdaptive(net.minecraft.entity.Entity, net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;D)V

  private void applySlotBoost(net.minecraft.entity.Entity, double, double, double, double, double);
    descriptor: (Lnet/minecraft/entity/Entity;DDDDD)V

  private void maintainEngine(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)V

  private void applyThrottle(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)V

  private double getEntityThrottle(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)D

  private void syncGear(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  private void autoGear(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/mission/AutonomousState;)V

  private static boolean isLeaderStopped(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void holdStop(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  private static boolean isTaxiingState(com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lcom/norwood/mcheli/wingman/mission/AutonomousState;)Z

  private static boolean isAfhThrottleState(com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lcom/norwood/mcheli/wingman/mission/AutonomousState;)Z

  private void taxiPushPosition(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  private boolean isHelicopter(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void forceVtolOff(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private void forceVtolOn(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private float getCurrentRotYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private float getCurrentRotPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private void setRotYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private void setRotPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private float getCurrentRotRoll(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private void setRotRoll(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private net.minecraft.entity.Entity getMcheliRider(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/entity/Entity;

  private static boolean lambda$applySiblingRepulsion$0(java.util.Map$Entry, net.minecraft.entity.Entity);
    descriptor: (Ljava/util/Map$Entry;Lnet/minecraft/entity/Entity;)Z

  static {};
    descriptor: ()V
}
Compiled from "AutonomousState.java"
public final class com.norwood.mcheli.wingman.mission.AutonomousState extends java.lang.Enum<com.norwood.mcheli.wingman.mission.AutonomousState> {
  public static final com.norwood.mcheli.wingman.mission.AutonomousState NONE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAXI_OUT;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ALIGN;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAKEOFF_ROLL;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CLIMB;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ENROUTE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ATTACK;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState LOITER;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState DESCEND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_DOWNWIND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_BASE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_FINAL;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState LANDING;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAXI_IN;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState PARKED;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TRANSIT_TO;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ON_STATION;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState STRIKE_PASS;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState RTB;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState VTOL_TAKEOFF;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState VTOL_LAND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  private static final com.norwood.mcheli.wingman.mission.AutonomousState[] $VALUES;
    descriptor: [Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static com.norwood.mcheli.wingman.mission.AutonomousState[] values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  public static com.norwood.mcheli.wingman.mission.AutonomousState valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  private com.norwood.mcheli.wingman.mission.AutonomousState();
    descriptor: (Ljava/lang/String;I)V

  private static com.norwood.mcheli.wingman.mission.AutonomousState[] $values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  static {};
    descriptor: ()V
}
Compiled from "MissionOrder.java"
public class com.norwood.mcheli.wingman.mission.MissionOrder {
  public java.util.Set<com.norwood.mcheli.wingman.mission.MissionType> missionTypes;
    descriptor: Ljava/util/Set;
  public java.util.Set<java.lang.String> weapons;
    descriptor: Ljava/util/Set;
  public double targetX;
    descriptor: D
  public double targetZ;
    descriptor: D
  public int timeLimitSeconds;
    descriptor: I
  public java.lang.String baseId;
    descriptor: Ljava/lang/String;
  public double orbitRadius;
    descriptor: D
  public double cruiseAlt;
    descriptor: D
  public int strikePasses;
    descriptor: I
  public java.lang.String ferryDestBase;
    descriptor: Ljava/lang/String;
  public boolean orbitAttack;
    descriptor: Z
  public boolean useVstol;
    descriptor: Z
  public java.lang.String arrivalRouteId;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.wingman.mission.MissionOrder();
    descriptor: ()V

  public int timeLimitTicks();
    descriptor: ()I

  public boolean hasType(com.norwood.mcheli.wingman.mission.MissionType);
    descriptor: (Lcom/norwood/mcheli/wingman/mission/MissionType;)Z

  public boolean isExclusive();
    descriptor: ()Z
}
Compiled from "MissionType.java"
public final class com.norwood.mcheli.wingman.mission.MissionType extends java.lang.Enum<com.norwood.mcheli.wingman.mission.MissionType> {
  public static final com.norwood.mcheli.wingman.mission.MissionType CAP;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType CAS;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType STRIKE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType ESCORT;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType RECON;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType FERRY;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  private static final com.norwood.mcheli.wingman.mission.MissionType[] $VALUES;
    descriptor: [Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static com.norwood.mcheli.wingman.mission.MissionType[] values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/MissionType;

  public static com.norwood.mcheli.wingman.mission.MissionType valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/wingman/mission/MissionType;

  private com.norwood.mcheli.wingman.mission.MissionType();
    descriptor: (Ljava/lang/String;I)V

  public boolean isExclusive();
    descriptor: ()Z

  public java.util.Set<java.lang.String> defaultWeapons();
    descriptor: ()Ljava/util/Set;

  public java.lang.String displayName();
    descriptor: ()Ljava/lang/String;

  private static com.norwood.mcheli.wingman.mission.MissionType[] $values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/MissionType;

  static {};
    descriptor: ()V
}
Compiled from "WingmanEntry.java"
public class com.norwood.mcheli.wingman.wingman.WingmanEntry {
  public static final int ATK_NONE;
    descriptor: I
  public static final int ATK_MANUAL;
    descriptor: I
  public static final int ATK_AUTO;
    descriptor: I
  public com.norwood.mcheli.wingman.wingman.WingmanState state;
    descriptor: Lcom/norwood/mcheli/wingman/wingman/WingmanState;
  public net.minecraft.entity.Entity leader;
    descriptor: Lnet/minecraft/entity/Entity;
  public int formationSlot;
    descriptor: I
  public int attackMode;
    descriptor: I
  public java.util.UUID manualTargetId;
    descriptor: Ljava/util/UUID;
  public java.util.UUID currentAutoTarget;
    descriptor: Ljava/util/UUID;
  public int weaponSeat;
    descriptor: I
  public java.lang.String weaponType;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.wingman.mission.AutonomousState autoState;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public java.util.List<com.norwood.mcheli.wingman.mission.MissionNode> mission;
    descriptor: Ljava/util/List;
  public int missionIndex;
    descriptor: I
  public int missionNodeTimer;
    descriptor: I
  public double autoTargetX;
    descriptor: D
  public double autoTargetY;
    descriptor: D
  public double autoTargetZ;
    descriptor: D
  public com.norwood.mcheli.wingman.mission.MissionOrder order;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionOrder;
  public int orderTimer;
    descriptor: I
  public double orbitAngle;
    descriptor: D
  public int strikePassesRemaining;
    descriptor: I
  public java.lang.String assignedParkingId;
    descriptor: Ljava/lang/String;
  public java.lang.String departureRouteId;
    descriptor: Ljava/lang/String;
  public java.util.List<java.lang.String> taxiWpQueue;
    descriptor: Ljava/util/List;
  public int taxiWpIndex;
    descriptor: I
  public int reconMobCount;
    descriptor: I
  public java.lang.String rtbReason;
    descriptor: Ljava/lang/String;
  public int diagTick;
    descriptor: I
  public boolean vtolHoverMode;
    descriptor: Z
  public int vtolNozzleMode;
    descriptor: I
  public boolean vtolOnSent;
    descriptor: Z
  public double taxiPreX;
    descriptor: D
  public double taxiPreZ;
    descriptor: D
  public double landingRollSpeed;
    descriptor: D
  public float parkingHeadingYaw;
    descriptor: F
  public double groundRollY;
    descriptor: D
  public boolean isAutonomous();
    descriptor: ()Z

  public boolean hasOrder();
    descriptor: ()Z

  public com.norwood.mcheli.wingman.mission.MissionNode currentNode();
    descriptor: ()Lcom/norwood/mcheli/wingman/mission/MissionNode;

  public void advanceMission();
    descriptor: ()V

  public com.norwood.mcheli.wingman.wingman.WingmanEntry(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public com.norwood.mcheli.wingman.wingman.WingmanEntry();
    descriptor: ()V
}
Compiled from "WingmanRegistry.java"
public class com.norwood.mcheli.wingman.wingman.WingmanRegistry {
  private static final java.util.Map<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry> entries;
    descriptor: Ljava/util/Map;
  public com.norwood.mcheli.wingman.wingman.WingmanRegistry();
    descriptor: ()V

  public static synchronized void put(java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Ljava/util/UUID;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  public static synchronized void remove(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public static synchronized com.norwood.mcheli.wingman.wingman.WingmanEntry get(java.util.UUID);
    descriptor: (Ljava/util/UUID;)Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;

  public static synchronized java.util.Map<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry> snapshot();
    descriptor: ()Ljava/util/Map;

  public static synchronized int countForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static synchronized void removeForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public static synchronized java.util.List<java.util.Map$Entry<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry>> snapshotForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Ljava/util/List;

  private static boolean lambda$removeForLeader$0(net.minecraft.entity.Entity, java.util.Map$Entry);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/util/Map$Entry;)Z

  static {};
    descriptor: ()V
}
```

### customNpcsJar

Archive `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\Custom NPCs 1.12.2 Unofficial-v.4.431-08Aug2025-Snapshot.jar`. SHA-256 `3CCA966C65B6B6F84593813864176A518CFA47DE7F5355EC4897ADEAD5416DF9`.
Command `javap -p -s -classpath "D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\Custom NPCs 1.12.2 Unofficial-v.4.431-08Aug2025-Snapshot.jar" <classes listed below>`.
```text
Compiled from "Faction.java"
public class noppes.npcs.controllers.data.Faction implements noppes.npcs.api.handler.data.IFaction {
  public java.util.HashSet<java.lang.Integer> attackFactions;
    descriptor: Ljava/util/HashSet;
  public java.util.HashSet<java.lang.Integer> frendFactions;
    descriptor: Ljava/util/HashSet;
  public int id;
    descriptor: I
  public int color;
    descriptor: I
  public int defaultPoints;
    descriptor: I
  public int friendlyPoints;
    descriptor: I
  public int neutralPoints;
    descriptor: I
  public boolean getsAttacked;
    descriptor: Z
  public boolean hideFaction;
    descriptor: Z
  public java.lang.String name;
    descriptor: Ljava/lang/String;
  public java.lang.String description;
    descriptor: Ljava/lang/String;
  public net.minecraft.util.ResourceLocation flag;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public noppes.npcs.controllers.data.FactionOptions factions;
    descriptor: Lnoppes/npcs/controllers/data/FactionOptions;
  public noppes.npcs.controllers.data.Faction();
    descriptor: ()V

  public noppes.npcs.controllers.data.Faction(int, java.lang.String, int, int);
    descriptor: (ILjava/lang/String;II)V

  public void addHostile(int);
    descriptor: (I)V

  public boolean getAttackedByMobs();
    descriptor: ()Z

  public int getColor();
    descriptor: ()I

  public int getDefaultPoints();
    descriptor: ()I

  public java.lang.String getDescription();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getFlag();
    descriptor: ()Ljava/lang/String;

  public int[] getHostileList();
    descriptor: ()[I

  public int getId();
    descriptor: ()I

  public boolean getIsHidden();
    descriptor: ()Z

  public java.lang.String getName();
    descriptor: ()Ljava/lang/String;

  public boolean hasHostile(int);
    descriptor: (I)Z

  public boolean hostileToFaction(int);
    descriptor: (I)Z

  public boolean hostileToNpc(noppes.npcs.api.entity.ICustomNpc<?>);
    descriptor: (Lnoppes/npcs/api/entity/ICustomNpc;)Z

  public boolean isAggressiveToNpc(noppes.npcs.entity.EntityNPCInterface);
    descriptor: (Lnoppes/npcs/entity/EntityNPCInterface;)Z

  public boolean isAggressiveToPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isFriendlyToPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isNeutralToPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public int playerStatus(noppes.npcs.api.entity.IPlayer<?>);
    descriptor: (Lnoppes/npcs/api/entity/IPlayer;)I

  public void load(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void removeHostile(int);
    descriptor: (I)V

  public void save();
    descriptor: ()V

  public void setAttackedByMobs(boolean);
    descriptor: (Z)V

  public void setDefaultPoints(int);
    descriptor: (I)V

  public void setDescription(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setFlag(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setIsHidden(boolean);
    descriptor: (Z)V

  public net.minecraft.nbt.NBTTagCompound save(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;
}
Compiled from "DataAdvanced.java"
public class noppes.npcs.entity.data.DataAdvanced implements noppes.npcs.api.entity.data.INPCAdvanced {
  public boolean attackOtherFactions;
    descriptor: Z
  public boolean defendFaction;
    descriptor: Z
  public boolean disablePitch;
    descriptor: Z
  public boolean orderedLines;
    descriptor: Z
  public boolean throughWalls;
    descriptor: Z
  public noppes.npcs.roles.JobInterface jobInterface;
    descriptor: Lnoppes/npcs/roles/JobInterface;
  public noppes.npcs.roles.RoleInterface roleInterface;
    descriptor: Lnoppes/npcs/roles/RoleInterface;
  private java.lang.String angrySound;
    descriptor: Ljava/lang/String;
  private java.lang.String deathSound;
    descriptor: Ljava/lang/String;
  private java.lang.String hurtSound;
    descriptor: Ljava/lang/String;
  private java.lang.String idleSound;
    descriptor: Ljava/lang/String;
  private java.lang.String stepSound;
    descriptor: Ljava/lang/String;
  private final noppes.npcs.entity.EntityNPCInterface npc;
    descriptor: Lnoppes/npcs/entity/EntityNPCInterface;
  public noppes.npcs.controllers.data.Lines interactLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.Lines npcInteractLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.Lines worldLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.Lines attackLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.Lines killedLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.Lines killLines;
    descriptor: Lnoppes/npcs/controllers/data/Lines;
  public noppes.npcs.controllers.data.FactionOptions factions;
    descriptor: Lnoppes/npcs/controllers/data/FactionOptions;
  public noppes.npcs.entity.EntityNPCInterface spawner;
    descriptor: Lnoppes/npcs/entity/EntityNPCInterface;
  public noppes.npcs.entity.data.DataScenes scenes;
    descriptor: Lnoppes/npcs/entity/data/DataScenes;
  public java.util.HashSet<java.lang.Integer> attackFactions;
    descriptor: Ljava/util/HashSet;
  public java.util.HashSet<java.lang.Integer> friendFactions;
    descriptor: Ljava/util/HashSet;
  public noppes.npcs.entity.data.DataAdvanced(noppes.npcs.entity.EntityNPCInterface);
    descriptor: (Lnoppes/npcs/entity/EntityNPCInterface;)V

  public noppes.npcs.controllers.data.Line getAttackLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public noppes.npcs.controllers.data.Line getInteractLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public noppes.npcs.controllers.data.Line getKilledLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public noppes.npcs.controllers.data.Line getKillLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public java.lang.String getLine(int, int);
    descriptor: (II)Ljava/lang/String;

  public int getLineCount(int);
    descriptor: (I)I

  private noppes.npcs.controllers.data.Lines getLines(int);
    descriptor: (I)Lnoppes/npcs/controllers/data/Lines;

  public noppes.npcs.controllers.data.Line getNPCInteractLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public java.lang.String getSound(int);
    descriptor: (I)Ljava/lang/String;

  public noppes.npcs.controllers.data.Line getWorldLine();
    descriptor: ()Lnoppes/npcs/controllers/data/Line;

  public boolean hasWorldLines();
    descriptor: ()Z

  private boolean isAggressive(noppes.npcs.controllers.data.PlayerFactionData, net.minecraft.entity.player.EntityPlayer, noppes.npcs.controllers.data.Faction);
    descriptor: (Lnoppes/npcs/controllers/data/PlayerFactionData;Lnet/minecraft/entity/player/EntityPlayer;Lnoppes/npcs/controllers/data/Faction;)Z

  public boolean isAggressiveToNpc(noppes.npcs.entity.EntityNPCInterface);
    descriptor: (Lnoppes/npcs/entity/EntityNPCInterface;)Z

  public boolean isAggressiveToPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void playSound(int, float, float);
    descriptor: (IFF)V

  public void load(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void setJob(int);
    descriptor: (I)V

  public void setLine(int, int, java.lang.String, java.lang.String);
    descriptor: (IILjava/lang/String;Ljava/lang/String;)V

  public void setRole(int);
    descriptor: (I)V

  public void setSound(int, java.lang.String);
    descriptor: (ILjava/lang/String;)V

  public void tryDefendFaction(int, net.minecraft.entity.EntityLivingBase, net.minecraft.entity.EntityLivingBase);
    descriptor: (ILnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/entity/EntityLivingBase;)V

  public net.minecraft.nbt.NBTTagCompound save(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  private static noppes.npcs.controllers.data.Line lambda$setLine$0(java.lang.Integer);
    descriptor: (Ljava/lang/Integer;)Lnoppes/npcs/controllers/data/Line;
}
Compiled from "DataAI.java"
public class noppes.npcs.entity.data.DataAI implements noppes.npcs.api.entity.data.INPCAi {
  public boolean attackInvisible;
    descriptor: Z
  public boolean avoidsSun;
    descriptor: Z
  public boolean avoidsWater;
    descriptor: Z
  public boolean canLeap;
    descriptor: Z
  public boolean canSprint;
    descriptor: Z
  public boolean canSwim;
    descriptor: Z
  public boolean directLOS;
    descriptor: Z
  public boolean movingPause;
    descriptor: Z
  public boolean npcInteracting;
    descriptor: Z
  public boolean reactsToFire;
    descriptor: Z
  public boolean returnToStart;
    descriptor: Z
  public boolean stopAndInteract;
    descriptor: Z
  public boolean aiDisabled;
    descriptor: Z
  public boolean canBeCollide;
    descriptor: Z
  public int animationType;
    descriptor: I
  public int doorInteract;
    descriptor: I
  public int findShelter;
    descriptor: I
  public int movementType;
    descriptor: I
  private int moveSpeed;
    descriptor: I
  public int movingPattern;
    descriptor: I
  public int movingPos;
    descriptor: I
  private int movingType;
    descriptor: I
  public int onAttack;
    descriptor: I
  public int orientation;
    descriptor: I
  private int standingType;
    descriptor: I
  private int tacticalRadius;
    descriptor: I
  public int tacticalVariant;
    descriptor: I
  public int walkingRange;
    descriptor: I
  private int maxHurtResistantTime;
    descriptor: I
  public float bodyOffsetX;
    descriptor: F
  public float bodyOffsetY;
    descriptor: F
  public float bodyOffsetZ;
    descriptor: F
  public float stepheight;
    descriptor: F
  private net.minecraft.util.math.BlockPos startPos;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private java.util.List<int[]> movingPath;
    descriptor: Ljava/util/List;
  private final noppes.npcs.entity.EntityNPCInterface npc;
    descriptor: Lnoppes/npcs/entity/EntityNPCInterface;
  public noppes.npcs.entity.data.DataAI(noppes.npcs.entity.EntityNPCInterface);
    descriptor: (Lnoppes/npcs/entity/EntityNPCInterface;)V

  public void appendMovingPath(int[]);
    descriptor: ([I)V

  public void clearMovingPath();
    descriptor: ()V

  public void decreaseMovingPath();
    descriptor: ()V

  public int getAnimation();
    descriptor: ()I

  public boolean getAttackInvisible();
    descriptor: ()Z

  public boolean getAttackLOS();
    descriptor: ()Z

  public boolean getAvoidsWater();
    descriptor: ()Z

  public boolean getCanSwim();
    descriptor: ()Z

  public int getCurrentAnimation();
    descriptor: ()I

  public int[] getCurrentMovingPath();
    descriptor: ()[I

  public double getDistanceSqToPathPoint();
    descriptor: ()D

  public int getDoorInteract();
    descriptor: ()I

  public boolean getInteractWithNPCs();
    descriptor: ()Z

  public boolean getLeapAtTarget();
    descriptor: ()Z

  public java.util.List<int[]> getMovingPath();
    descriptor: ()Ljava/util/List;

  public boolean getMovingPathPauses();
    descriptor: ()Z

  public int[] getMovingPathPos(int);
    descriptor: (I)[I

  public int getMovingPathSize();
    descriptor: ()I

  public int getMovingPathType();
    descriptor: ()I

  public int getMovingPos();
    descriptor: ()I

  public int getMovingType();
    descriptor: ()I

  public int getNavigationType();
    descriptor: ()I

  public int getRetaliateType();
    descriptor: ()I

  public boolean getReturnsHome();
    descriptor: ()Z

  public int getSheltersFrom();
    descriptor: ()I

  public int getStandingType();
    descriptor: ()I

  public int[] getStartArray();
    descriptor: ()[I

  public noppes.npcs.api.IPos getStartPos();
    descriptor: ()Lnoppes/npcs/api/IPos;

  public boolean getStopOnInteract();
    descriptor: ()Z

  public int getTacticalRange();
    descriptor: ()I

  public int getTacticalType();
    descriptor: ()I

  public int getWalkingSpeed();
    descriptor: ()I

  public int getWanderingRange();
    descriptor: ()I

  public int getMaxHurtResistantTime();
    descriptor: ()I

  public void incrementMovingPath();
    descriptor: ()V

  public void readToNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void setAnimation(int);
    descriptor: (I)V

  public void setAttackInvisible(boolean);
    descriptor: (Z)V

  public void setAttackLOS(boolean);
    descriptor: (Z)V

  public void setAvoidsWater(boolean);
    descriptor: (Z)V

  public void setCanSwim(boolean);
    descriptor: (Z)V

  public void setDoorInteract(int);
    descriptor: (I)V

  public void setInteractWithNPCs(boolean);
    descriptor: (Z)V

  public void setLeapAtTarget(boolean);
    descriptor: (Z)V

  public void setMovingPath(java.util.List<int[]>);
    descriptor: (Ljava/util/List;)V

  public void setMovingPathPos(int, int[]);
    descriptor: (I[I)V

  public void setMovingPathType(int, boolean);
    descriptor: (IZ)V

  public void setMovingPos(int);
    descriptor: (I)V

  public void setMovingType(int);
    descriptor: (I)V

  public void setNavigationType(int);
    descriptor: (I)V

  public void setRetaliateType(int);
    descriptor: (I)V

  public void setReturnsHome(boolean);
    descriptor: (Z)V

  public void setSheltersFrom(int);
    descriptor: (I)V

  public void setStandingType(int);
    descriptor: (I)V

  public void setStartPos(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)V

  public void setStartPos(double, double, double);
    descriptor: (DDD)V

  public void setStartPos(noppes.npcs.api.IPos);
    descriptor: (Lnoppes/npcs/api/IPos;)V

  public void setStopOnInteract(boolean);
    descriptor: (Z)V

  public void setTacticalRange(int);
    descriptor: (I)V

  public void setTacticalType(int);
    descriptor: (I)V

  public void setWalkingSpeed(int);
    descriptor: (I)V

  public void setWanderingRange(int);
    descriptor: (I)V

  public void setMaxHurtResistantTime(int);
    descriptor: (I)V

  public boolean shouldReturnHome();
    descriptor: ()Z

  public net.minecraft.util.math.BlockPos startPos();
    descriptor: ()Lnet/minecraft/util/math/BlockPos;

  public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public boolean isAIDisabled();
    descriptor: ()Z

  public void setIsAIDisabled(boolean);
    descriptor: (Z)V

  public boolean canBeCollide();
    descriptor: ()Z

  public void setCanBeCollide(boolean);
    descriptor: (Z)V
}
Compiled from "EntityNPCInterface.java"
public abstract class noppes.npcs.entity.EntityNPCInterface extends net.minecraft.entity.EntityCreature implements net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData,net.minecraft.command.ICommandSender,net.minecraft.entity.IRangedAttackMob,net.minecraft.entity.passive.IAnimals,net.minecraft.entity.INpc {
  public static net.minecraftforge.common.util.FakePlayer ChatEventPlayer;
    descriptor: Lnet/minecraftforge/common/util/FakePlayer;
  public static net.minecraftforge.common.util.FakePlayer CommandPlayer;
    descriptor: Lnet/minecraftforge/common/util/FakePlayer;
  public static net.minecraftforge.common.util.FakePlayer GenericPlayer;
    descriptor: Lnet/minecraftforge/common/util/FakePlayer;
  public static noppes.npcs.util.GameProfileAlt ChatEventProfile;
    descriptor: Lnoppes/npcs/util/GameProfileAlt;
  public static noppes.npcs.util.GameProfileAlt CommandProfile;
    descriptor: Lnoppes/npcs/util/GameProfileAlt;
  public static noppes.npcs.util.GameProfileAlt GenericProfile;
    descriptor: Lnoppes/npcs/util/GameProfileAlt;
  protected static net.minecraft.network.datasync.DataParameter<java.lang.Integer> Animation;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  public static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> Attacking;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> FactionData;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> Interacting;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> IsDead;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> JobData;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> RoleData;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Boolean> Walking;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  public static final net.minecraft.network.datasync.DataParameter<java.lang.Float> AimRotationYaw;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  public noppes.npcs.entity.data.DataAbilities abilities;
    descriptor: Lnoppes/npcs/entity/data/DataAbilities;
  public noppes.npcs.entity.data.DataDisplay display;
    descriptor: Lnoppes/npcs/entity/data/DataDisplay;
  public noppes.npcs.entity.data.DataStats stats;
    descriptor: Lnoppes/npcs/entity/data/DataStats;
  public noppes.npcs.entity.data.DataAI ais;
    descriptor: Lnoppes/npcs/entity/data/DataAI;
  public noppes.npcs.entity.data.DataInventory inventory;
    descriptor: Lnoppes/npcs/entity/data/DataInventory;
  public noppes.npcs.entity.data.DataAdvanced advanced;
    descriptor: Lnoppes/npcs/entity/data/DataAdvanced;
  public noppes.npcs.entity.data.DataScript script;
    descriptor: Lnoppes/npcs/entity/data/DataScript;
  public noppes.npcs.entity.data.DataAnimation animation;
    descriptor: Lnoppes/npcs/entity/data/DataAnimation;
  public int animationStart;
    descriptor: I
  public int currentAnimation;
    descriptor: I
  public float baseWidth;
    descriptor: F
  public float baseHeight;
    descriptor: F
  public float baseEyeHeight;
    descriptor: F
  public float eyeHeight;
    descriptor: F
  public net.minecraft.world.BossInfoServer bossInfo;
    descriptor: Lnet/minecraft/world/BossInfoServer;
  public noppes.npcs.ai.CombatHandler combatHandler;
    descriptor: Lnoppes/npcs/ai/CombatHandler;
  public int[] dialogs;
    descriptor: [I
  public noppes.npcs.controllers.data.Faction faction;
    descriptor: Lnoppes/npcs/controllers/data/Faction;
  public double field_20061_w;
    descriptor: D
  public double field_20062_v;
    descriptor: D
  public double field_20063_u;
    descriptor: D
  public double field_20064_t;
    descriptor: D
  public double field_20065_s;
    descriptor: D
  public double field_20066_r;
    descriptor: D
  public boolean hasDied;
    descriptor: Z
  public java.util.List<net.minecraft.entity.EntityLivingBase> interactingEntities;
    descriptor: Ljava/util/List;
  public noppes.npcs.ai.attack.EntityAICustom aiAttackTarget;
    descriptor: Lnoppes/npcs/ai/attack/EntityAICustom;
  public noppes.npcs.ai.EntityAIAnimation animateAi;
    descriptor: Lnoppes/npcs/ai/EntityAIAnimation;
  public noppes.npcs.ai.target.EntityAILook lookAi;
    descriptor: Lnoppes/npcs/ai/target/EntityAILook;
  public noppes.npcs.ai.movement.EntityAIReturn returnAi;
    descriptor: Lnoppes/npcs/ai/movement/EntityAIReturn;
  public net.minecraft.entity.Entity lookAt;
    descriptor: Lnet/minecraft/entity/Entity;
  public float[] lookPos;
    descriptor: [F
  public boolean updateLook;
    descriptor: Z
  public noppes.npcs.entity.EntityNPCInterface aiOwnerNPC;
    descriptor: Lnoppes/npcs/entity/EntityNPCInterface;
  public boolean aiIsSneak;
    descriptor: Z
  public long killedTime;
    descriptor: J
  public int lastInteract;
    descriptor: I
  public int homeDimensionId;
    descriptor: I
  public noppes.npcs.controllers.LinkedNpcController$LinkedData linkedData;
    descriptor: Lnoppes/npcs/controllers/LinkedNpcController$LinkedData;
  public long linkedLast;
    descriptor: J
  public java.lang.String linkedName;
    descriptor: Ljava/lang/String;
  public noppes.npcs.IChatMessages messages;
    descriptor: Lnoppes/npcs/IChatMessages;
  public int npcVersion;
    descriptor: I
  public float scaleX;
    descriptor: F
  public float scaleY;
    descriptor: F
  public float scaleZ;
    descriptor: F
  private double startYPos;
    descriptor: D
  private int taskCount;
    descriptor: I
  public net.minecraft.util.ResourceLocation textureCloakLocation;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation textureGlowLocation;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation textureLocation;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public noppes.npcs.entity.data.DataTimers timers;
    descriptor: Lnoppes/npcs/entity/data/DataTimers;
  public long totalTicksAlive;
    descriptor: J
  public noppes.npcs.controllers.data.DataTransform transform;
    descriptor: Lnoppes/npcs/controllers/data/DataTransform;
  public boolean updateClient;
    descriptor: Z
  private boolean wasKilled;
    descriptor: Z
  public noppes.npcs.api.entity.ICustomNpc<?> wrappedNPC;
    descriptor: Lnoppes/npcs/api/entity/ICustomNpc;
  public boolean updateAI;
    descriptor: Z
  public net.minecraft.pathfinding.Path navigating;
    descriptor: Lnet/minecraft/pathfinding/Path;
  private long initTime;
    descriptor: J
  private boolean isOldSneaking;
    descriptor: Z
  public final java.util.Map<net.minecraft.entity.Entity, double[]> hitboxRiding;
    descriptor: Ljava/util/Map;
  public noppes.npcs.entity.EntityNPCInterface(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public void addInteract(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  public void addRegularEntries();
    descriptor: ()V

  public void func_184178_b(net.minecraft.entity.player.EntityPlayerMP);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;)V

  public void func_70024_g(double, double, double);
    descriptor: (DDD)V

  protected float func_70655_b(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)F

  protected void func_110147_ax();
    descriptor: ()V

  public boolean func_70652_k(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private boolean tryAttackEntityAsMob(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)Z

  private boolean canBlockDamageSource(net.minecraft.util.DamageSource);
    descriptor: (Lnet/minecraft/util/DamageSource;)Z

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  private boolean customAttackEntityFrom(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  public void func_82196_d(net.minecraft.entity.EntityLivingBase, float);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;F)V

  private double calculateStartYPos(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)D

  private net.minecraft.util.math.BlockPos calculateTopPos(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;

  public boolean func_70686_a(java.lang.Class<? extends net.minecraft.entity.EntityLivingBase>);
    descriptor: (Ljava/lang/Class;)Z

  public boolean func_70067_L();
    descriptor: ()Z

  public boolean func_184652_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean func_70104_M();
    descriptor: ()Z

  public boolean func_70648_aU();
    descriptor: ()Z

  protected boolean func_70692_ba();
    descriptor: ()Z

  public boolean canFly();
    descriptor: ()Z

  public boolean canSee(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void clearTasks(net.minecraft.entity.ai.EntityAITasks);
    descriptor: (Lnet/minecraft/entity/ai/EntityAITasks;)V

  public void cloakUpdate();
    descriptor: ()V

  protected void func_70665_d(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)V

  protected int func_70682_h(int);
    descriptor: (I)I

  public void delete();
    descriptor: ()V

  public void doorInteractType();
    descriptor: ()V

  protected void func_82160_b(boolean, int);
    descriptor: (ZI)V

  protected void func_70628_a(boolean, int);
    descriptor: (ZI)V

  protected void func_70088_a();
    descriptor: ()V

  public int followRange();
    descriptor: ()I

  public boolean func_94059_bO();
    descriptor: ()Z

  public java.lang.Iterable<net.minecraft.item.ItemStack> func_184193_aE();
    descriptor: ()Ljava/lang/Iterable;

  public float func_180484_a(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)F

  public boolean func_70601_bi();
    descriptor: ()Z

  public net.minecraft.entity.Entity func_174793_f();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public net.minecraft.entity.EnumCreatureAttribute func_70668_bt();
    descriptor: ()Lnet/minecraft/entity/EnumCreatureAttribute;

  public net.minecraft.util.SoundEvent func_184615_bR();
    descriptor: ()Lnet/minecraft/util/SoundEvent;

  private noppes.npcs.controllers.data.Dialog getDialog(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Lnoppes/npcs/controllers/data/Dialog;

  public net.minecraft.world.World func_130014_f_();
    descriptor: ()Lnet/minecraft/world/World;

  public noppes.npcs.controllers.data.Faction getFaction();
    descriptor: ()Lnoppes/npcs/controllers/data/Faction;

  public net.minecraft.entity.player.EntityPlayerMP getFakeChatPlayer();
    descriptor: ()Lnet/minecraft/entity/player/EntityPlayerMP;

  public java.lang.Iterable<net.minecraft.item.ItemStack> func_184214_aD();
    descriptor: ()Ljava/lang/Iterable;

  public net.minecraft.item.ItemStack func_184614_ca();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_184592_cb();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_184582_a(net.minecraft.inventory.EntityEquipmentSlot);
    descriptor: (Lnet/minecraft/inventory/EntityEquipmentSlot;)Lnet/minecraft/item/ItemStack;

  public java.lang.String getJobData();
    descriptor: ()Ljava/lang/String;

  public boolean func_110167_bD();
    descriptor: ()Z

  public int func_70641_bl();
    descriptor: ()I

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public net.minecraft.entity.EntityLivingBase getOwner();
    descriptor: ()Lnet/minecraft/entity/EntityLivingBase;

  public net.minecraft.util.math.BlockPos func_180425_c();
    descriptor: ()Lnet/minecraft/util/math/BlockPos;

  public net.minecraft.util.math.Vec3d func_174791_d();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.block.material.EnumPushReaction func_184192_z();
    descriptor: ()Lnet/minecraft/block/material/EnumPushReaction;

  public java.lang.String getRoleData();
    descriptor: ()Ljava/lang/String;

  protected float func_70647_i();
    descriptor: ()F

  public float getSpeed();
    descriptor: ()F

  public float getStartXPos();
    descriptor: ()F

  public double getStartYPos();
    descriptor: ()D

  public float getStartZPos();
    descriptor: ()F

  public int func_70627_aG();
    descriptor: ()I

  public void givePlayerItem(net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)V

  public boolean hasOwner();
    descriptor: ()Z

  public boolean isAttacking();
    descriptor: ()Z

  public boolean func_70089_S();
    descriptor: ()Z

  public boolean isFollower();
    descriptor: ()Z

  public boolean isFriend(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isInRange(double, double, double, double);
    descriptor: (DDDD)Z

  public boolean isInRange(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)Z

  public boolean isInteracting();
    descriptor: ()Z

  public boolean func_82150_aj();
    descriptor: ()Z

  public boolean func_98034_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isKilled();
    descriptor: ()Z

  public boolean isMoving();
    descriptor: ()Z

  public boolean func_184191_r(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean func_70608_bn();
    descriptor: ()Z

  public boolean func_70687_e(net.minecraft.potion.PotionEffect);
    descriptor: (Lnet/minecraft/potion/PotionEffect;)Z

  public boolean func_96092_aw();
    descriptor: ()Z

  public boolean func_70093_af();
    descriptor: ()Z

  public boolean isVeryNearAssignedPlace();
    descriptor: ()Z

  public boolean isWalking();
    descriptor: ()Z

  public void func_70653_a(net.minecraft.entity.Entity, float, double, double);
    descriptor: (Lnet/minecraft/entity/Entity;FDD)V

  public boolean nearPosition(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)Z

  public void onAttack(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  protected void func_82167_n(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void func_70108_f(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void onCollide();
    descriptor: ()V

  public void func_70645_a(net.minecraft.util.DamageSource);
    descriptor: (Lnet/minecraft/util/DamageSource;)V

  public void func_70609_aI();
    descriptor: ()V

  public void func_70636_d();
    descriptor: ()V

  public void func_70071_h_();
    descriptor: ()V

  protected void playHurtSound(net.minecraft.util.DamageSource, boolean);
    descriptor: (Lnet/minecraft/util/DamageSource;Z)V

  public void func_70642_aH();
    descriptor: ()V

  protected void func_180429_a(net.minecraft.util.math.BlockPos, net.minecraft.block.Block);
    descriptor: (Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;)V

  public boolean func_184645_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  public void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void func_184203_c(net.minecraft.entity.player.EntityPlayerMP);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;)V

  public void reset();
    descriptor: ()V

  public void reset(int);
    descriptor: (I)V

  public void say(net.minecraft.entity.player.EntityPlayer, noppes.npcs.controllers.data.Line);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnoppes/npcs/controllers/data/Line;)V

  public void saySurrounding(noppes.npcs.controllers.data.Line);
    descriptor: (Lnoppes/npcs/controllers/data/Line;)V

  public void seekShelter();
    descriptor: ()V

  public void setPriorityAttackTarget(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  public void func_70624_b(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  public void setCurrentAnimation(int);
    descriptor: (I)V

  public void setDataWatcher(net.minecraft.network.datasync.EntityDataManager);
    descriptor: (Lnet/minecraft/network/datasync/EntityDataManager;)V

  public void func_70106_y();
    descriptor: ()V

  public void setFaction(int);
    descriptor: (I)V

  public void func_175449_a(net.minecraft.util.math.BlockPos, int);
    descriptor: (Lnet/minecraft/util/math/BlockPos;I)V

  public void setImmuneToFire(boolean);
    descriptor: (Z)V

  public void func_70110_aj();
    descriptor: ()V

  public void func_184201_a(net.minecraft.inventory.EntityEquipmentSlot, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/inventory/EntityEquipmentSlot;Lnet/minecraft/item/ItemStack;)V

  public void setJobData(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setMoveType();
    descriptor: ()V

  public void func_181015_d(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)V

  private void setResponse();
    descriptor: ()V

  public void setRoleData(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void func_184724_a(boolean);
    descriptor: (Z)V

  public noppes.npcs.entity.EntityProjectile shoot(double, double, double, int, net.minecraft.item.ItemStack, boolean);
    descriptor: (DDDILnet/minecraft/item/ItemStack;Z)Lnoppes/npcs/entity/EntityProjectile;

  public noppes.npcs.entity.EntityProjectile shoot(net.minecraft.entity.EntityLivingBase, int, net.minecraft.item.ItemStack, boolean);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;ILnet/minecraft/item/ItemStack;Z)Lnoppes/npcs/entity/EntityProjectile;

  public boolean shouldDismountInWater(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void tpTo(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)V

  public void func_191986_a(float, float, float);
    descriptor: (FFF)V

  public void updateAiClient();
    descriptor: ()V

  public void updateAnimationClient();
    descriptor: ()V

  public void updateClient();
    descriptor: ()V

  public void updateHitbox();
    descriptor: ()V

  public void updateNavClient();
    descriptor: ()V

  public void updateTargetClient();
    descriptor: ()V

  private void updateTasks();
    descriptor: ()V

  public void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.nbt.NBTTagCompound writeSpawnData();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public float func_70047_e();
    descriptor: ()F

  public void addRidingEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void func_180430_e(float, float);
    descriptor: (FF)V

  private void lambda$processInteract$4();
    descriptor: ()V

  private void lambda$onLivingUpdate$3();
    descriptor: ()V

  private boolean lambda$attackEntityWithRangedAttack$2(net.minecraft.item.ItemStack, noppes.npcs.entity.EntityProjectile, net.minecraft.util.math.BlockPos, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/item/ItemStack;Lnoppes/npcs/entity/EntityProjectile;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;)Z

  private void lambda$attackEntityAsMob$1(net.minecraft.entity.Entity, noppes.npcs.client.model.animation.AnimationConfig);
    descriptor: (Lnet/minecraft/entity/Entity;Lnoppes/npcs/client/model/animation/AnimationConfig;)V

  private void lambda$attackEntityAsMob$0(net.minecraft.entity.Entity, noppes.npcs.client.model.animation.AnimationFrameConfig);
    descriptor: (Lnet/minecraft/entity/Entity;Lnoppes/npcs/client/model/animation/AnimationFrameConfig;)V

  static {};
    descriptor: ()V
}
```

### techgunsJar

Archive `D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\techguns-2.2.0.1.jar`. SHA-256 `3A635790470150D5E13F79F71371A027C6C9ED1DC308847B8408036F5FABDAAD`.
Command `javap -p -s -classpath "D:\ElyPrismLauncher\instances\RDP-V3-Lab\minecraft\mods\techguns-2.2.0.1.jar" <classes listed below>`.
```text
Compiled from "TGSpawnerNPCData.java"
public class techguns.capabilities.TGSpawnerNPCData {
  protected net.minecraft.util.math.BlockPos spawnerPos;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public techguns.capabilities.TGSpawnerNPCData();
    descriptor: ()V

  public boolean hasSpawner();
    descriptor: ()Z

  public net.minecraft.util.math.BlockPos getSpawnerPos();
    descriptor: ()Lnet/minecraft/util/math/BlockPos;

  public void setSpawnerPos(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)V

  public static techguns.capabilities.TGSpawnerNPCData get(techguns.entities.npcs.ITGSpawnerNPC);
    descriptor: (Ltechguns/entities/npcs/ITGSpawnerNPC;)Ltechguns/capabilities/TGSpawnerNPCData;

  public void tryRelink(net.minecraft.world.World, techguns.entities.npcs.ITGSpawnerNPC);
    descriptor: (Lnet/minecraft/world/World;Ltechguns/entities/npcs/ITGSpawnerNPC;)V

  public void saveToNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void loadFromNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V
}
Compiled from "TurretEntityAINearestAttackableTarget.java"
public class techguns.entities.ai.TurretEntityAINearestAttackableTarget<T extends net.minecraft.entity.EntityLivingBase> extends net.minecraft.entity.ai.EntityAINearestAttackableTarget<T> {
  protected double yOffset;
    descriptor: D
  public techguns.entities.ai.TurretEntityAINearestAttackableTarget(net.minecraft.entity.EntityCreature, java.lang.Class<T>, int, boolean, boolean, com.google.common.base.Predicate<? super T>, double);
    descriptor: (Lnet/minecraft/entity/EntityCreature;Ljava/lang/Class;IZZLcom/google/common/base/Predicate;D)V

  protected net.minecraft.util.math.AxisAlignedBB func_188511_a(double);
    descriptor: (D)Lnet/minecraft/util/math/AxisAlignedBB;
}
Compiled from "TurretEntityAIWatchClosest.java"
public class techguns.entities.ai.TurretEntityAIWatchClosest extends net.minecraft.entity.ai.EntityAIBase {
  protected net.minecraft.entity.EntityLiving entity;
    descriptor: Lnet/minecraft/entity/EntityLiving;
  protected net.minecraft.entity.Entity closestEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  protected float maxDistanceForPlayer;
    descriptor: F
  private int lookTime;
    descriptor: I
  private final float chance;
    descriptor: F
  protected double yOffset;
    descriptor: D
  protected java.lang.Class<? extends net.minecraft.entity.Entity> watchedClass;
    descriptor: Ljava/lang/Class;
  public techguns.entities.ai.TurretEntityAIWatchClosest(net.minecraft.entity.EntityLiving, java.lang.Class<? extends net.minecraft.entity.Entity>, float, double);
    descriptor: (Lnet/minecraft/entity/EntityLiving;Ljava/lang/Class;FD)V

  public techguns.entities.ai.TurretEntityAIWatchClosest(net.minecraft.entity.EntityLiving, java.lang.Class<? extends net.minecraft.entity.Entity>, float, float, double);
    descriptor: (Lnet/minecraft/entity/EntityLiving;Ljava/lang/Class;FFD)V

  public boolean func_75250_a();
    descriptor: ()Z

  public boolean func_75253_b();
    descriptor: ()Z

  public void func_75249_e();
    descriptor: ()V

  public void func_75251_c();
    descriptor: ()V

  public void func_75246_d();
    descriptor: ()V
}
Compiled from "TurretGui.java"
public class techguns.gui.TurretGui extends techguns.gui.PoweredTileEntGui {
  public static final net.minecraft.util.ResourceLocation texture;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  protected techguns.tileentities.TurretTileEnt tile;
    descriptor: Ltechguns/tileentities/TurretTileEnt;
  public techguns.gui.TurretGui(net.minecraft.entity.player.InventoryPlayer, techguns.tileentities.TurretTileEnt);
    descriptor: (Lnet/minecraft/entity/player/InventoryPlayer;Ltechguns/tileentities/TurretTileEnt;)V

  protected void func_146976_a(float, int, int);
    descriptor: (FII)V

  protected void func_146979_b(int, int);
    descriptor: (II)V

  public void func_73866_w_();
    descriptor: ()V

  static {};
    descriptor: ()V
}
Compiled from "TurretContainer.java"
class techguns.gui.containers.TurretContainer$1 extends techguns.gui.widgets.SlotMachineInput {
  final techguns.gui.containers.TurretContainer this$0;
    descriptor: Ltechguns/gui/containers/TurretContainer;
  techguns.gui.containers.TurretContainer$1(techguns.gui.containers.TurretContainer, techguns.tileentities.operation.ItemStackHandlerPlus, int, int, int);
    descriptor: (Ltechguns/gui/containers/TurretContainer;Ltechguns/tileentities/operation/ItemStackHandlerPlus;III)V

  public java.lang.String func_178171_c();
    descriptor: ()Ljava/lang/String;
}
Compiled from "TurretContainer.java"
class techguns.gui.containers.TurretContainer$2 extends techguns.gui.widgets.SlotItemHandlerOutput {
  final techguns.gui.containers.TurretContainer this$0;
    descriptor: Ltechguns/gui/containers/TurretContainer;
  techguns.gui.containers.TurretContainer$2(techguns.gui.containers.TurretContainer, net.minecraftforge.items.IItemHandler, int, int, int);
    descriptor: (Ltechguns/gui/containers/TurretContainer;Lnet/minecraftforge/items/IItemHandler;III)V

  public java.lang.String func_178171_c();
    descriptor: ()Ljava/lang/String;
}
Compiled from "TurretContainer.java"
public class techguns.gui.containers.TurretContainer extends techguns.gui.containers.RedstoneTileContainer {
  public static final int FIELD_SYNC_ID_POWER_STORED;
    descriptor: I
  protected static final int FIELD_SYNC_ID_TURRETDEATH;
    descriptor: I
  protected static final int FIELD_SYNC_ID_REPAIRTIME;
    descriptor: I
  protected int lastRepairTime;
    descriptor: I
  protected boolean lastTurretDeath;
    descriptor: Z
  protected techguns.tileentities.TurretTileEnt tile;
    descriptor: Ltechguns/tileentities/TurretTileEnt;
  protected int lastPowerStored;
    descriptor: I
  public techguns.gui.containers.TurretContainer(net.minecraft.entity.player.InventoryPlayer, techguns.tileentities.TurretTileEnt);
    descriptor: (Lnet/minecraft/entity/player/InventoryPlayer;Ltechguns/tileentities/TurretTileEnt;)V

  public void func_75142_b();
    descriptor: ()V

  public void func_75137_b(int, int);
    descriptor: (II)V

  public net.minecraft.item.ItemStack func_82846_b(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Lnet/minecraft/item/ItemStack;
}
Compiled from "IControlReceiver.java"
public interface techguns.tileentities.IControlReceiver {
  public abstract boolean hasPermission(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public abstract void receiveControl(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void receiveControl(net.minecraft.entity.player.EntityPlayerMP, net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/nbt/NBTTagCompound;)V
}
Compiled from "TurretTileEnt.java"
class techguns.tileentities.TurretTileEnt$1 extends techguns.tileentities.operation.ItemStackHandlerPlus {
  final techguns.tileentities.TurretTileEnt this$0;
    descriptor: Ltechguns/tileentities/TurretTileEnt;
  techguns.tileentities.TurretTileEnt$1(techguns.tileentities.TurretTileEnt, int);
    descriptor: (Ltechguns/tileentities/TurretTileEnt;I)V

  protected void onContentsChanged(int);
    descriptor: (I)V

  protected boolean allowItemInSlot(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  protected boolean allowExtractFromSlot(int, int);
    descriptor: (II)Z
}
Compiled from "TurretTileEnt.java"
class techguns.tileentities.TurretTileEnt$2 {
  static final int[] $SwitchMap$net$minecraft$util$EnumFacing;
    descriptor: [I
  static {};
    descriptor: ()V
}
Compiled from "TurretTileEnt.java"
public class techguns.tileentities.TurretTileEnt extends techguns.tileentities.BasicPoweredTileEnt implements net.minecraft.util.ITickable {
  public static final int SLOT_INPUT1;
    descriptor: I
  public static final int INPUTS_SIZE;
    descriptor: I
  public static final int SLOT_OUTPUT1;
    descriptor: I
  public static final int OUTPUTS_SIZE;
    descriptor: I
  public static final int SLOT_WEAPON;
    descriptor: I
  public static final int SLOT_ARMOR;
    descriptor: I
  public static final int BUTTON_ID_TARGET_ANIMALS;
    descriptor: I
  public static final int BUTTON_ID_PVP_SETTING;
    descriptor: I
  public techguns.entities.npcs.NPCTurret mountedTurret;
    descriptor: Ltechguns/entities/npcs/NPCTurret;
  public boolean turretDeath;
    descriptor: Z
  public int repairTime;
    descriptor: I
  public int turretHealTime;
    descriptor: I
  public boolean attackAnimals;
    descriptor: Z
  protected net.minecraft.util.EnumFacing facing;
    descriptor: Lnet/minecraft/util/EnumFacing;
  protected byte pvpsetting;
    descriptor: B
  private long lastRequest;
    descriptor: J
  public techguns.tileentities.TurretTileEnt();
    descriptor: ()V

  public net.minecraft.util.text.ITextComponent func_145748_c_();
    descriptor: ()Lnet/minecraft/util/text/ITextComponent;

  public int getRepairTimeScaled(int);
    descriptor: (I)I

  public void readClientDataFromNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public boolean hasRotation();
    descriptor: ()Z

  public void rotateTile(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)V

  public void writeClientDataToNBT(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public net.minecraft.util.EnumFacing getFacing();
    descriptor: ()Lnet/minecraft/util/EnumFacing;

  public void setFacing(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)V

  public net.minecraft.item.ItemStack getWeapon();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public boolean consumeAmmo();
    descriptor: ()Z

  protected void doReload(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  protected int getRepairTimeMax();
    descriptor: ()I

  protected int getRepairPowerAmount();
    descriptor: ()I

  protected int getOperationPowerAmount();
    descriptor: ()I

  protected int getPowerAmountHealTick();
    descriptor: ()I

  protected int getHealTickDelay();
    descriptor: ()I

  public void setMountedTurret(techguns.entities.npcs.NPCTurret);
    descriptor: (Ltechguns/entities/npcs/NPCTurret;)V

  public int getTurretArmorValue();
    descriptor: ()I

  public void onTurretDeath();
    descriptor: ()V

  public void buttonClicked(int, net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  public void updateWeapon();
    descriptor: ()V

  public void func_73660_a();
    descriptor: ()V

  public int getTurretTier();
    descriptor: ()I

  public net.minecraft.util.ResourceLocation getTurretBaseTexture();
    descriptor: ()Lnet/minecraft/util/ResourceLocation;

  public void setTurretPosition();
    descriptor: ()V

  public void spawnTurret(net.minecraft.world.World, net.minecraft.util.math.BlockPos, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;F)V

  public void spawnTurret(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public void onBlockBreak();
    descriptor: ()V

  public byte getPvpSetting();
    descriptor: ()B
}
```

### HBM multiblock opening signatures
```text
Compiled from "BlockDummyable.java"
public abstract class com.hbm.blocks.BlockDummyable extends net.minecraft.block.BlockContainer implements com.hbm.blocks.ICustomBlockHighlight,com.hbm.interfaces.ICopiable,com.hbm.world.gen.nbt.INBTBlockTransformable,com.hbm.items.IDynamicModels {
  public static final net.minecraft.block.properties.PropertyInteger META;
    descriptor: Lnet/minecraft/block/properties/PropertyInteger;
  public static final int offset;
    descriptor: I
  public static final int extra;
    descriptor: I
  private static final long NO_CORE;
    descriptor: J
  private static final net.minecraft.util.math.AxisAlignedBB DETAIL_AABB;
    descriptor: Lnet/minecraft/util/math/AxisAlignedBB;
  public static boolean safeRem;
    descriptor: Z
  public java.util.List<net.minecraft.util.math.AxisAlignedBB> bounding;
    descriptor: Ljava/util/List;
  public com.hbm.blocks.BlockDummyable(net.minecraft.block.material.Material, java.lang.String);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;)V

  public com.hbm.blocks.BlockDummyable(net.minecraft.block.material.Material, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/block/material/Material;Ljava/lang/String;Z)V

  public net.minecraft.block.state.BlockFaceShape func_193383_a(net.minecraft.world.IBlockAccess, net.minecraft.block.state.IBlockState, net.minecraft.util.math.BlockPos, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/block/state/BlockFaceShape;

  protected int getMaxCoreSearchSteps();
    descriptor: ()I

  protected boolean isSameMultiblock(net.minecraft.block.Block);
    descriptor: (Lnet/minecraft/block/Block;)Z

  private long findCoreSerialized(net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos, net.minecraft.util.math.BlockPos$MutableBlockPos);
    descriptor: (Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos$MutableBlockPos;)J

  private long findCoreSerialized(net.minecraft.world.IBlockAccess, int, int, int, net.minecraft.util.math.BlockPos$MutableBlockPos);
    descriptor: (Lnet/minecraft/world/IBlockAccess;IIILnet/minecraft/util/math/BlockPos$MutableBlockPos;)J

  public net.minecraft.util.math.BlockPos findCore(net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;

  public net.minecraft.tileentity.TileEntity findCoreTE(net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;

  public net.minecraft.tileentity.TileEntity findCoreTE(net.minecraft.world.IBlockAccess, int, int, int);
    descriptor: (Lnet/minecraft/world/IBlockAccess;III)Lnet/minecraft/tileentity/TileEntity;

  public int[] findCore(net.minecraft.world.IBlockAccess, int, int, int);
    descriptor: (Lnet/minecraft/world/IBlockAccess;III)[I

  public void func_189540_a(net.minecraft.block.state.IBlockState, net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.Block, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V

  public void func_180650_b(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, java.util.Random);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V

  private boolean isOrphan(net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z

  private void cascadeOrphans(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V

  public void func_180633_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.EntityLivingBase, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;)V

  protected boolean standardOpenBehavior(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;I)Z

  protected boolean standardOpenBehavior(net.minecraft.world.World, int, int, int, net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/world/World;IIILnet/minecraft/entity/player/EntityPlayer;I)Z

  protected int getMetaForCore(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;I)I

  public com.hbm.lib.ForgeDirection getDirModified(com.hbm.lib.ForgeDirection);
    descriptor: (Lcom/hbm/lib/ForgeDirection;)Lcom/hbm/lib/ForgeDirection;

  protected final net.minecraft.util.EnumFacing getDirModified(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/EnumFacing;

  public boolean checkRequirement(net.minecraft.world.World, int, int, int, com.hbm.lib.ForgeDirection, int);
    descriptor: (Lnet/minecraft/world/World;IIILcom/hbm/lib/ForgeDirection;I)Z

  protected void fillSpace(net.minecraft.world.World, int, int, int, com.hbm.lib.ForgeDirection, int);
    descriptor: (Lnet/minecraft/world/World;IIILcom/hbm/lib/ForgeDirection;I)V

  public void makeExtra(net.minecraft.world.World, int, int, int);
    descriptor: (Lnet/minecraft/world/World;III)V

  public void removeExtra(net.minecraft.world.World, int, int, int);
    descriptor: (Lnet/minecraft/world/World;III)V

  public boolean hasExtra(int);
    descriptor: (I)Z

  public void func_180663_b(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V

  public boolean useDetailedHitbox();
    descriptor: ()Z

  public void func_185477_a(net.minecraft.block.state.IBlockState, net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.util.math.AxisAlignedBB, java.util.List<net.minecraft.util.math.AxisAlignedBB>, net.minecraft.entity.Entity, boolean);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;Lnet/minecraft/entity/Entity;Z)V

  private com.hbm.lib.ForgeDirection getRotationFromState(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Lcom/hbm/lib/ForgeDirection;

  public static net.minecraft.util.math.AxisAlignedBB getAABBRotationOffset(net.minecraft.util.math.AxisAlignedBB, double, double, double, com.hbm.lib.ForgeDirection);
    descriptor: (Lnet/minecraft/util/math/AxisAlignedBB;DDDLcom/hbm/lib/ForgeDirection;)Lnet/minecraft/util/math/AxisAlignedBB;

  public boolean func_149662_c(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public boolean func_149637_q(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public boolean func_149721_r(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public boolean isNormalCube(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean func_176225_a(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z

  protected net.minecraft.block.state.BlockStateContainer func_180661_e();
    descriptor: ()Lnet/minecraft/block/state/BlockStateContainer;

  public int func_176201_c(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)I

  public net.minecraft.block.state.IBlockState func_176203_a(int);
    descriptor: (I)Lnet/minecraft/block/state/IBlockState;

  public abstract int[] getDimensions();
    descriptor: ()[I

  public abstract int getOffset();
    descriptor: ()I

  public int getHeightOffset();
    descriptor: ()I

  public boolean shouldDrawHighlight(net.minecraft.world.World, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z

  public void drawHighlight(net.minecraftforge.client.event.DrawBlockHighlightEvent, net.minecraft.world.World, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraftforge/client/event/DrawBlockHighlightEvent;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V

  public boolean func_176214_u(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public boolean canCreatureSpawn(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos, net.minecraft.entity.EntityLiving$SpawnPlacementType);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/EntityLiving$SpawnPlacementType;)Z

  public net.minecraft.util.math.AxisAlignedBB func_185496_a(net.minecraft.block.state.IBlockState, net.minecraft.world.IBlockAccess, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/AxisAlignedBB;

  public net.minecraft.nbt.NBTTagCompound getSettings(net.minecraft.world.World, int, int, int);
    descriptor: (Lnet/minecraft/world/World;III)Lnet/minecraft/nbt/NBTTagCompound;

  public void pasteSettings(net.minecraft.nbt.NBTTagCompound, int, net.minecraft.world.World, net.minecraft.entity.player.EntityPlayer, int, int, int);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;ILnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;III)V

  public java.lang.String[] infoForDisplay(net.minecraft.world.World, int, int, int);
    descriptor: (Lnet/minecraft/world/World;III)[Ljava/lang/String;

  public int transformMeta(int, int);
    descriptor: (II)I

  public void bakeModel(net.minecraftforge.client.event.ModelBakeEvent);
    descriptor: (Lnet/minecraftforge/client/event/ModelBakeEvent;)V

  public void registerModel();
    descriptor: ()V

  public void registerSprite(net.minecraft.client.renderer.texture.TextureMap);
    descriptor: (Lnet/minecraft/client/renderer/texture/TextureMap;)V

  public net.minecraft.util.EnumBlockRenderType func_149645_b(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/util/EnumBlockRenderType;

  public net.minecraft.util.BlockRenderLayer func_180664_k();
    descriptor: ()Lnet/minecraft/util/BlockRenderLayer;

  public boolean canRenderInLayer(net.minecraft.block.state.IBlockState, net.minecraft.util.BlockRenderLayer);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockRenderLayer;)Z

  public net.minecraft.client.renderer.block.statemap.StateMapperBase getStateMapper(net.minecraft.util.ResourceLocation);
    descriptor: (Lnet/minecraft/util/ResourceLocation;)Lnet/minecraft/client/renderer/block/statemap/StateMapperBase;

  public int[][] getAllDimensions();
    descriptor: ()[[I

  public double[][] getAABBExtras();
    descriptor: ()[[D

  public void drawPlacementHighlight(net.minecraft.entity.player.EntityPlayer, float);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;F)V

  static {};
    descriptor: ()V

  private static java.lang.String jvmdowngrader$concat$bakeModel$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "IGUIProvider.java"
public interface com.hbm.tileentity.IGUIProvider {
  public abstract net.minecraft.inventory.Container provideContainer(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/inventory/Container;

  public abstract net.minecraft.client.gui.GuiScreen provideGUI(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Lnet/minecraft/client/gui/GuiScreen;

  public java.lang.Object getModInstanceForGui();
    descriptor: ()Ljava/lang/Object;
}

```


### WarTech platform registration and dispatch signatures

The bytecode route index and complete disassembly are saved in .gradle/layered-air-defense/wartech-platform-route-index.txt and wartech-platform-routes.txt. Exact envelope acceptance is pending runtime fixtures.
```text
Compiled from "DeployableItem.java"
public final class com.wartec.wartecmod.port.content.DeployableItem extends com.wartec.wartecmod.port.content.PortIntentItem {
  public com.wartec.wartecmod.port.content.DeployableItem(java.lang.String, net.minecraft.creativetab.CreativeTabs, java.lang.String, java.lang.String...);
    descriptor: (Ljava/lang/String;Lnet/minecraft/creativetab/CreativeTabs;Ljava/lang/String;[Ljava/lang/String;)V

  public net.minecraft.util.EnumActionResult func_180614_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Lnet/minecraft/util/EnumActionResult;

  public void func_77624_a(net.minecraft.item.ItemStack, net.minecraft.world.World, java.util.List<java.lang.String>, net.minecraft.client.util.ITooltipFlag);
    descriptor: (Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Ljava/util/List;Lnet/minecraft/client/util/ITooltipFlag;)V
}
Compiled from "PortBlock.java"
public class com.wartec.wartecmod.port.content.PortBlock extends net.minecraft.block.Block {
  private final java.lang.String legacyRegistryName;
    descriptor: Ljava/lang/String;
  public com.wartec.wartecmod.port.content.PortBlock(java.lang.String, net.minecraft.block.material.Material, net.minecraft.creativetab.CreativeTabs, float, float, net.minecraft.block.SoundType);
    descriptor: (Ljava/lang/String;Lnet/minecraft/block/material/Material;Lnet/minecraft/creativetab/CreativeTabs;FFLnet/minecraft/block/SoundType;)V

  public java.lang.String getLegacyRegistryName();
    descriptor: ()Ljava/lang/String;

  public void func_180633_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.EntityLivingBase, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;)V

  public boolean hasTileEntity(net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/block/state/IBlockState;)Z

  public net.minecraft.tileentity.TileEntity createTileEntity(net.minecraft.world.World, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/tileentity/TileEntity;

  public boolean func_180639_a(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand, net.minecraft.util.EnumFacing, float, float, float);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z

  public void func_189540_a(net.minecraft.block.state.IBlockState, net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.Block, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V

  public void func_180663_b(net.minecraft.world.World, net.minecraft.util.math.BlockPos, net.minecraft.block.state.IBlockState);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V

  private boolean isPoweredMachine();
    descriptor: ()Z

  private boolean isGeranLauncher();
    descriptor: ()Z

  private boolean isLegacyModelBlock();
    descriptor: ()Z

  private boolean isControlBlock();
    descriptor: ()Z

  private int legacyGuiId();
    descriptor: ()I
}
Compiled from "SiloInterceptorItem.java"
public final class com.wartec.wartecmod.port.content.SiloInterceptorItem extends com.wartec.wartecmod.port.content.PortItem {
  public com.wartec.wartecmod.port.content.SiloInterceptorItem();
    descriptor: ()V

  public void func_77624_a(net.minecraft.item.ItemStack, net.minecraft.world.World, java.util.List<java.lang.String>, net.minecraft.client.util.ITooltipFlag);
    descriptor: (Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Ljava/util/List;Lnet/minecraft/client/util/ITooltipFlag;)V
}
Compiled from "WarTechContent.java"
public final class com.wartec.wartecmod.port.content.WarTechContent {
  private static final java.util.List<net.minecraft.item.Item> ITEMS;
    descriptor: Ljava/util/List;
  private static final java.util.List<net.minecraft.block.Block> BLOCKS;
    descriptor: Ljava/util/List;
  private static final java.util.Map<java.lang.String, net.minecraft.item.Item> ITEMS_BY_LEGACY_NAME;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.String, net.minecraft.block.Block> BLOCKS_BY_LEGACY_NAME;
    descriptor: Ljava/util/Map;
  public static final net.minecraft.item.Item ITEM_CRUISE_MISSILE_NO_WARHEAD_TIER_1;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_ENGINE_INLET_SECTION_TIER_1;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_TURBOFAN_ENGINE_TIER_1;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_SOLID_BOOSTER;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_HE_CM;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_CLUSTER;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_BUSTER;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_EMP;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_TB;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_NUCLEAR_CM;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_HCM;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_KKV;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_H_WARHEAD;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_GAS;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_WARHEAD_NEUTRON;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_1;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_2;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_3;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_4;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_5;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_GUIDANCE_SYSTEM_TIER_6;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_CRUISE_FINS_SMALL;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_CRUISE_FINS_BIG;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_CRUISE_WINGS;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_PLATE_U238;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_INGOT_ARMOR_STEEL;
    descriptor: Lnet/minecraft/item/Item;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_HE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_CLUSTER;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_BUSTER;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_EMP;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_TB;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CRUISE_MISSILE_H;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_SUPERSONIC_CRUISE_MISSILE_HE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_SUPERSONIC_CRUISE_MISSILE_H;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_HYPERSONIC_CRUISE_MISSILE_HE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_HYPERSONIC_CRUISE_MISSILE_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_LRHW_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_SLBM;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_MICRO_GAS;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_MICRO_NEUTRON;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_ANTI_AIR_TIER_1;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_ANTI_AIR_TIER_2;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_ANTI_AIR_TIER_3;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_ANTI_BALLISTIC_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_TOMAHAWK_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_KALIBR_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_CJ10_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_ISKANDER_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ITEM_MISSILE_ASAT;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem STORM_SHADOW;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem GERAN_DRONE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem GERAN_5_DRONE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem ANTI_RADIATION_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem KH555_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem FP5_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem FP7_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem S8000_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem GRAD_ROCKET;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem URAGAN_ROCKET;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem SMERCH_ROCKET;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.MissileItem HIMARS_ROCKET;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem D30;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem CAESAR;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem GRAD;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem HIMARS;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem URAGAN;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem SMERCH;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem BUK_M3;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem OSA;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem RADAR_9S18;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final net.minecraft.item.Item ITEM_MINCED_MEAT_RAW;
    descriptor: Lnet/minecraft/item/Item;
  public static final net.minecraft.item.Item ITEM_MINCED_MEAT_COOKED;
    descriptor: Lnet/minecraft/item/Item;
  public static final com.wartec.wartecmod.port.content.WarTechSatelliteItem SAT_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/WarTechSatelliteItem;
  public static final com.wartec.wartecmod.port.content.WarTechSatelliteItem SAT_EMP;
    descriptor: Lcom/wartec/wartecmod/port/content/WarTechSatelliteItem;
  public static final com.wartec.wartecmod.port.content.TargetFinderItem ITEM_TARGET_FINDER;
    descriptor: Lcom/wartec/wartecmod/port/content/TargetFinderItem;
  public static final com.wartec.wartecmod.port.content.MissileStrikeCallerItem ITEM_MISSILE_STRIKE_CALLER;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileStrikeCallerItem;
  public static final com.wartec.wartecmod.port.content.ArtilleryTargetDesignatorItem ARTILLERY_TARGET_DESIGNATOR;
    descriptor: Lcom/wartec/wartecmod/port/content/ArtilleryTargetDesignatorItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem MQ9_REAPER_DRONE;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.VariantItem MQ9_PAYLOAD;
    descriptor: Lcom/wartec/wartecmod/port/content/VariantItem;
  public static final com.wartec.wartecmod.port.content.Mq9FlaresItem MQ9_FLARES;
    descriptor: Lcom/wartec/wartecmod/port/content/Mq9FlaresItem;
  public static final com.wartec.wartecmod.port.content.SalvageWrenchItem WARTEC_SALVAGE_WRENCH;
    descriptor: Lcom/wartec/wartecmod/port/content/SalvageWrenchItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem MOBILE_ARTILLERY;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.ArtilleryAmmoItem ARTILLERY_AMMO;
    descriptor: Lcom/wartec/wartecmod/port/content/ArtilleryAmmoItem;
  public static final com.wartec.wartecmod.port.content.HimarsAmmoItem HIMARS_AMMO;
    descriptor: Lcom/wartec/wartecmod/port/content/HimarsAmmoItem;
  public static final com.wartec.wartecmod.port.content.WarTechSatelliteItem KINETIC_BOMBARDMENT_SATELLITE;
    descriptor: Lcom/wartec/wartecmod/port/content/WarTechSatelliteItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem MOBILE_RADAR_TRUCK;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem S400_LONG_RANGE_RADAR;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem AIR_DEFENSE_COMMAND_TRUCK;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem ELECTRONIC_WARFARE_UNIT;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem MOBILE_AIR_DEFENSE_SYSTEM;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.PantsirAmmoBeltItem PANTSIR_30MM_BELT;
    descriptor: Lcom/wartec/wartecmod/port/content/PantsirAmmoBeltItem;
  public static final com.wartec.wartecmod.port.content.PortIntentItem WARTECH_IFF_CONFIGURATOR;
    descriptor: Lcom/wartec/wartecmod/port/content/PortIntentItem;
  public static final com.wartec.wartecmod.port.content.VariantItem STRATEGIC_BOMB;
    descriptor: Lcom/wartec/wartecmod/port/content/VariantItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem TU95_STRATEGIC_BOMBER;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem TACTICAL_AIRCRAFT;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem SU27_TACTICAL_AIRCRAFT;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem ISKANDER_TEL;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem TOPOL_M_TEL;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem YARS_TEL;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.DeployableItem ORESHNIK_TEL;
    descriptor: Lcom/wartec/wartecmod/port/content/DeployableItem;
  public static final com.wartec.wartecmod.port.content.StrategicMissileItem STRATEGIC_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/StrategicMissileItem;
  public static final com.wartec.wartecmod.port.content.CruisePartItem CRUISE_MODULE;
    descriptor: Lcom/wartec/wartecmod/port/content/CruisePartItem;
  public static final com.wartec.wartecmod.port.content.CruiseBlueprintItem CRUISE_BLUEPRINT;
    descriptor: Lcom/wartec/wartecmod/port/content/CruiseBlueprintItem;
  public static final com.wartec.wartecmod.port.content.AssembledCruiseItem ASSEMBLED_CRUISE;
    descriptor: Lcom/wartec/wartecmod/port/content/AssembledCruiseItem;
  public static final com.wartec.wartecmod.port.content.UavPartItem UAV_MODULE;
    descriptor: Lcom/wartec/wartecmod/port/content/UavPartItem;
  public static final com.wartec.wartecmod.port.content.UavBlueprintItem UAV_BLUEPRINT;
    descriptor: Lcom/wartec/wartecmod/port/content/UavBlueprintItem;
  public static final com.wartec.wartecmod.port.content.AssembledUavItem ASSEMBLED_UAV;
    descriptor: Lcom/wartec/wartecmod/port/content/AssembledUavItem;
  public static final com.wartec.wartecmod.port.content.UavGuideBookItem UAV_GUIDE_BOOK;
    descriptor: Lcom/wartec/wartecmod/port/content/UavGuideBookItem;
  public static final com.wartec.wartecmod.port.content.UavReconReportItem UAV_RECON_REPORT;
    descriptor: Lcom/wartec/wartecmod/port/content/UavReconReportItem;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_CLUSTER;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_BUSTER;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_EMP;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_FAE;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_CRUISE_MISSILE_H;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_SUPERSONIC_CRUISE_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_SUPERSONIC_CRUISE_MISSILE_H;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_HYPERSONIC_CRUISE_MISSILE;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_HYPERSONIC_CRUISE_MISSILE_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_SATELLITE_NUCLEAR;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.LegacyLauncherBlock LAUNCH_TUBE;
    descriptor: Lcom/wartec/wartecmod/port/content/LegacyLauncherBlock;
  public static final com.wartec.wartecmod.port.content.LegacyLauncherBlock VLS_EXHAUST;
    descriptor: Lcom/wartec/wartecmod/port/content/LegacyLauncherBlock;
  public static final com.wartec.wartecmod.port.content.BallisticLauncherBlock BALLISTIC_MISSILE_LAUNCHER;
    descriptor: Lcom/wartec/wartecmod/port/content/BallisticLauncherBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock BLOCK_ARMOR_STEEL;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock BLOCK_REINFORCED_WOOD;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_US;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_SU;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_EU;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_AL;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_CH;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock DECO_BLOCK_FLAG_ISR;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.LegacyLauncherBlock GERAN_LAUNCHER;
    descriptor: Lcom/wartec/wartecmod/port/content/LegacyLauncherBlock;
  public static final com.wartec.wartecmod.port.content.PortBlock MOBILE_TURRET_PROXY;
    descriptor: Lcom/wartec/wartecmod/port/content/PortBlock;
  public static final com.wartec.wartecmod.port.content.LegacyLauncherBlock PATRIOT_LAUNCHER;
    descriptor: Lcom/wartec/wartecmod/port/content/LegacyLauncherBlock;
  public static final com.wartec.wartecmod.port.content.LegacyLauncherBlock S400_LAUNCHER;
    descriptor: Lcom/wartec/wartecmod/port/content/LegacyLauncherBlock;
  public static final com.wartec.wartecmod.port.content.AirRaidRelayBlock AIR_RAID_SIREN_RELAY;
    descriptor: Lcom/wartec/wartecmod/port/content/AirRaidRelayBlock;
  public static final com.wartec.wartecmod.port.content.CommunicationMastBlock LONG_RANGE_COMMUNICATION_MAST;
    descriptor: Lcom/wartec/wartecmod/port/content/CommunicationMastBlock;
  public static final com.wartec.wartecmod.port.content.CommunicationMastSegmentBlock LONG_RANGE_COMMUNICATION_MAST_SEGMENT;
    descriptor: Lcom/wartec/wartecmod/port/content/CommunicationMastSegmentBlock;
  public static final com.wartec.wartecmod.port.content.StrategicRadarBlock STRATEGIC_EARLY_WARNING_RADAR;
    descriptor: Lcom/wartec/wartecmod/port/content/StrategicRadarBlock;
  public static final com.wartec.wartecmod.port.content.StrategicRadarStructureBlock STRATEGIC_RADAR_STRUCTURE;
    descriptor: Lcom/wartec/wartecmod/port/content/StrategicRadarStructureBlock;
  public static final com.wartec.wartecmod.port.content.UavFabricatorBlock UAV_FABRICATOR;
    descriptor: Lcom/wartec/wartecmod/port/content/UavFabricatorBlock;
  public static final com.wartec.wartecmod.port.content.CruiseFabricatorBlock CRUISE_FABRICATOR;
    descriptor: Lcom/wartec/wartecmod/port/content/CruiseFabricatorBlock;
  public static final com.wartec.wartecmod.port.content.CruiseLaunchPointBlock CRUISE_LAUNCH_POINT;
    descriptor: Lcom/wartec/wartecmod/port/content/CruiseLaunchPointBlock;
  public static final com.wartec.wartecmod.port.content.CruiseLaunchPointBlock CRUISE_DRONE_RAIL;
    descriptor: Lcom/wartec/wartecmod/port/content/CruiseLaunchPointBlock;
  public static final com.wartec.wartecmod.port.content.UavLaunchPointBlock UAV_LAUNCH_POINT;
    descriptor: Lcom/wartec/wartecmod/port/content/UavLaunchPointBlock;
  public static final com.wartec.wartecmod.port.content.SiloInterceptorItem SILO_INTERCEPTOR;
    descriptor: Lcom/wartec/wartecmod/port/content/SiloInterceptorItem;
  public static final com.wartec.wartecmod.port.content.SiloBlock MISSILE_SILO;
    descriptor: Lcom/wartec/wartecmod/port/content/SiloBlock;
  public static final com.wartec.wartecmod.port.content.SiloBlock SILO_START;
    descriptor: Lcom/wartec/wartecmod/port/content/SiloBlock;
  public static final net.minecraft.block.Block SILO_DECK;
    descriptor: Lnet/minecraft/block/Block;
  public static final net.minecraft.block.Block SILO_LIGHT;
    descriptor: Lnet/minecraft/block/Block;
  public static final com.wartec.wartecmod.port.content.PlanningTerminalBlock PLANNING_TERMINAL;
    descriptor: Lcom/wartec/wartecmod/port/content/PlanningTerminalBlock;
  public static final com.wartec.wartecmod.port.content.UavMissionStationBlock UAV_MISSION_STATION;
    descriptor: Lcom/wartec/wartecmod/port/content/UavMissionStationBlock;
  private com.wartec.wartecmod.port.content.WarTechContent();
    descriptor: ()V

  public static void registerBlocks(net.minecraftforge.event.RegistryEvent$Register<net.minecraft.block.Block>);
    descriptor: (Lnet/minecraftforge/event/RegistryEvent$Register;)V

  public static void registerItems(net.minecraftforge.event.RegistryEvent$Register<net.minecraft.item.Item>);
    descriptor: (Lnet/minecraftforge/event/RegistryEvent$Register;)V

  public static void registerSounds(net.minecraftforge.event.RegistryEvent$Register<net.minecraft.util.SoundEvent>);
    descriptor: (Lnet/minecraftforge/event/RegistryEvent$Register;)V

  public static java.util.List<net.minecraft.item.Item> getItems();
    descriptor: ()Ljava/util/List;

  public static java.util.List<net.minecraft.block.Block> getBlocks();
    descriptor: ()Ljava/util/List;

  public static net.minecraft.item.Item getItemByLegacyName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lnet/minecraft/item/Item;

  public static net.minecraft.block.Block getBlockByLegacyName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lnet/minecraft/block/Block;

  private static net.minecraft.item.Item simple(java.lang.String, net.minecraft.creativetab.CreativeTabs, int);
    descriptor: (Ljava/lang/String;Lnet/minecraft/creativetab/CreativeTabs;I)Lnet/minecraft/item/Item;

  private static net.minecraft.item.Item food(java.lang.String, int, float, boolean);
    descriptor: (Ljava/lang/String;IFZ)Lnet/minecraft/item/Item;

  private static com.wartec.wartecmod.port.content.MissileItem missile(java.lang.String, com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Ljava/lang/String;Lcom/wartec/wartecmod/port/content/MissileProfile;)Lcom/wartec/wartecmod/port/content/MissileItem;

  private static com.wartec.wartecmod.port.content.DeployableItem deployable(java.lang.String, net.minecraft.creativetab.CreativeTabs, java.lang.String, java.lang.String...);
    descriptor: (Ljava/lang/String;Lnet/minecraft/creativetab/CreativeTabs;Ljava/lang/String;[Ljava/lang/String;)Lcom/wartec/wartecmod/port/content/DeployableItem;

  private static com.wartec.wartecmod.port.content.PortIntentItem intent(java.lang.String, net.minecraft.creativetab.CreativeTabs, int, com.wartec.wartecmod.port.content.IntentProvider$IntentKind, java.lang.String, java.lang.String...);
    descriptor: (Ljava/lang/String;Lnet/minecraft/creativetab/CreativeTabs;ILcom/wartec/wartecmod/port/content/IntentProvider$IntentKind;Ljava/lang/String;[Ljava/lang/String;)Lcom/wartec/wartecmod/port/content/PortIntentItem;

  private static com.wartec.wartecmod.port.content.PortBlock deco(java.lang.String, net.minecraft.block.material.Material, net.minecraft.block.SoundType);
    descriptor: (Ljava/lang/String;Lnet/minecraft/block/material/Material;Lnet/minecraft/block/SoundType;)Lcom/wartec/wartecmod/port/content/PortBlock;

  private static com.wartec.wartecmod.port.content.PortBlock flag(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/content/PortBlock;

  private static com.wartec.wartecmod.port.content.PortBlock block(java.lang.String, net.minecraft.block.material.Material, net.minecraft.creativetab.CreativeTabs, float, float, net.minecraft.block.SoundType);
    descriptor: (Ljava/lang/String;Lnet/minecraft/block/material/Material;Lnet/minecraft/creativetab/CreativeTabs;FFLnet/minecraft/block/SoundType;)Lcom/wartec/wartecmod/port/content/PortBlock;

  private static <T extends net.minecraft.block.Block> T addBlock(java.lang.String, T);
    descriptor: (Ljava/lang/String;Lnet/minecraft/block/Block;)Lnet/minecraft/block/Block;

  private static <T extends net.minecraft.item.Item> T addItem(java.lang.String, T);
    descriptor: (Ljava/lang/String;Lnet/minecraft/item/Item;)Lnet/minecraft/item/Item;

  private static void configure(net.minecraft.item.Item, java.lang.String, net.minecraft.creativetab.CreativeTabs);
    descriptor: (Lnet/minecraft/item/Item;Ljava/lang/String;Lnet/minecraft/creativetab/CreativeTabs;)V

  private static void registerSound(net.minecraftforge.event.RegistryEvent$Register<net.minecraft.util.SoundEvent>, java.lang.String);
    descriptor: (Lnet/minecraftforge/event/RegistryEvent$Register;Ljava/lang/String;)V

  private static java.lang.String normalizeLookup(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  static {};
    descriptor: ()V
}
Compiled from "EntitySiloInterceptor.java"
public final class com.wartec.wartecmod.port.entity.EntitySiloInterceptor extends com.wartec.wartecmod.port.entity.EntityWarTechBase implements net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData {
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> AGE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private java.util.UUID targetUuid;
    descriptor: Ljava/util/UUID;
  private double roof;
    descriptor: D
  private double start;
    descriptor: D
  private int lostTicks;
    descriptor: I
  private int reservedId;
    descriptor: I
  private long sourceKey;
    descriptor: J
  private boolean departing;
    descriptor: Z
  public com.wartec.wartecmod.port.entity.EntitySiloInterceptor(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  protected void func_70088_a();
    descriptor: ()V

  public boolean isCold();
    descriptor: ()Z

  public void configure(net.minecraft.entity.Entity, double, java.util.UUID, java.lang.String, long);
    descriptor: (Lnet/minecraft/entity/Entity;DLjava/util/UUID;Ljava/lang/String;J)V

  public java.util.UUID targetUuid();
    descriptor: ()Ljava/util/UUID;

  public com.wartec.wartecmod.port.entity.WarTechEntityType getEntityType();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/WarTechEntityType;

  protected int flightLifetime();
    descriptor: ()I

  protected void serverTick(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)V

  private void finish(net.minecraft.entity.Entity, boolean);
    descriptor: (Lnet/minecraft/entity/Entity;Z)V

  public void func_70106_y();
    descriptor: ()V

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  static {};
    descriptor: ()V
}
Compiled from "LegacySamGeometry.java"
public final class com.wartec.wartecmod.port.entity.LegacySamGeometry {
  private static final java.util.Map<java.lang.String, com.wartec.wartecmod.port.entity.AnimatedAssetScene> SCENES;
    descriptor: Ljava/util/Map;
  private com.wartec.wartecmod.port.entity.LegacySamGeometry();
    descriptor: ()V

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene scene(boolean);
    descriptor: (Z)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene$Pose pose(com.wartec.wartecmod.port.entity.AnimatedAssetScene, boolean, float, float, int, float);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;ZFFIF)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Pose;

  public static com.wartec.wartecmod.port.entity.LegacySamGeometry$Shot shot(boolean, float, float, int, net.minecraft.util.math.Vec3d);
    descriptor: (ZFFILnet/minecraft/util/math/Vec3d;)Lcom/wartec/wartecmod/port/entity/LegacySamGeometry$Shot;

  public static float desiredYaw(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)F

  public static float wrap(float);
    descriptor: (F)F

  public static float approach(float, float, float);
    descriptor: (FFF)F

  public static net.minecraft.util.math.Vec3d departureVelocity(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  private static boolean lambda$pose$1(com.wartec.wartecmod.port.entity.AnimatedAssetScene$Node);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Node;)Z

  private static com.wartec.wartecmod.port.entity.AnimatedAssetScene lambda$scene$0(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  static {};
    descriptor: ()V
}
Compiled from "ModernVehicleProfile.java"
public final class com.wartec.wartecmod.port.entity.ModernVehicleProfile extends java.lang.Enum<com.wartec.wartecmod.port.entity.ModernVehicleProfile> {
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile GRAD;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile HIMARS;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile URAGAN;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile SMERCH;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile BUK_M3;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile OSA;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static final com.wartec.wartecmod.port.entity.ModernVehicleProfile RADAR_9S18;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public final com.wartec.wartecmod.port.entity.WarTechEntityProfile entity;
    descriptor: Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;
  public final java.lang.String model;
    descriptor: Ljava/lang/String;
  public final int slots;
    descriptor: I
  public final int tier;
    descriptor: I
  public final int prepareTicks;
    descriptor: I
  public final int interval;
    descriptor: I
  public final int reloadTicks;
    descriptor: I
  public final float scale;
    descriptor: F
  private static final com.wartec.wartecmod.port.entity.ModernVehicleProfile[] $VALUES;
    descriptor: [Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;
  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile[] values();
    descriptor: ()[Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  private com.wartec.wartecmod.port.entity.ModernVehicleProfile(com.wartec.wartecmod.port.entity.WarTechEntityProfile, java.lang.String, int, int, float, int, int, int);
    descriptor: (Ljava/lang/String;ILcom/wartec/wartecmod/port/entity/WarTechEntityProfile;Ljava/lang/String;IIFIII)V

  public boolean isMlrs();
    descriptor: ()Z

  public boolean isRadar();
    descriptor: ()Z

  public net.minecraft.item.Item ammunition();
    descriptor: ()Lnet/minecraft/item/Item;

  public net.minecraft.item.Item deploymentItem();
    descriptor: ()Lnet/minecraft/item/Item;

  public static com.wartec.wartecmod.port.entity.ModernVehicleProfile of(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;

  static {};
    descriptor: ()V
}
Compiled from "ShoradGeometry.java"
public final class com.wartec.wartecmod.port.entity.ShoradGeometry {
  private static final java.util.Map<java.lang.Boolean, com.wartec.wartecmod.port.entity.AnimatedAssetScene> SCENES;
    descriptor: Ljava/util/Map;
  private com.wartec.wartecmod.port.entity.ShoradGeometry();
    descriptor: ()V

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene scene(boolean);
    descriptor: (Z)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene$Pose pose(com.wartec.wartecmod.port.entity.AnimatedAssetScene, boolean, float, float, float, float, int, float, double, double);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;ZFFFFIFDD)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Pose;

  private static float[] multiply(float[], float[]);
    descriptor: ([F[F)[F

  private static float[] q(float, float, float);
    descriptor: (FFF)[F

  public static com.wartec.wartecmod.port.entity.LegacySamGeometry$Shot shot(boolean, float, float, float, int, net.minecraft.util.math.Vec3d, float, float);
    descriptor: (ZFFFILnet/minecraft/util/math/Vec3d;FF)Lcom/wartec/wartecmod/port/entity/LegacySamGeometry$Shot;

  public static net.minecraft.util.math.Vec3d transform(float[], net.minecraft.util.math.Vec3d);
    descriptor: ([FLnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public static float desiredYaw(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d, float);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;F)F

  private static boolean lambda$pose$1(com.wartec.wartecmod.port.entity.AnimatedAssetScene$Node);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Node;)Z

  private static com.wartec.wartecmod.port.entity.AnimatedAssetScene lambda$scene$0(java.lang.Boolean);
    descriptor: (Ljava/lang/Boolean;)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  static {};
    descriptor: ()V
}
Compiled from "VehicleDimensions.java"
public final class com.wartec.wartecmod.port.entity.VehicleDimensions {
  private com.wartec.wartecmod.port.entity.VehicleDimensions();
    descriptor: ()V

  public static float scale(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)F

  public static float uavScale(com.wartec.wartecmod.port.uav.UavAirframe);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavAirframe;)F

  public static float missileScale(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public static float worldScale(com.wartec.wartecmod.port.entity.WarTechEntityProfile, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;Ljava/lang/String;)F

  public static double weaponTop(int);
    descriptor: (I)D

  public static double renderLift(com.wartec.wartecmod.port.entity.WarTechEntityProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityProfile;)D

  public static float blockScale(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public static float remoteScale(int);
    descriptor: (I)F

  public static net.minecraft.util.math.Vec3d uavStore(com.wartec.wartecmod.port.uav.UavAirframe, int, int);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavAirframe;II)Lnet/minecraft/util/math/Vec3d;

  public static double uavWingY(com.wartec.wartecmod.port.uav.UavAirframe, int);
    descriptor: (Lcom/wartec/wartecmod/port/uav/UavAirframe;I)D

  public static net.minecraft.util.math.Vec3d tuStore(int, int);
    descriptor: (II)Lnet/minecraft/util/math/Vec3d;

  public static double tuAttachY(int, int);
    descriptor: (II)D

  public static double tuStoreTop(int);
    descriptor: (I)D

  public static double tuStoreBodyTop(int);
    descriptor: (I)D
}
Compiled from "WarTechEntityRegistration.java"
public final class com.wartec.wartecmod.port.entity.WarTechEntityRegistration {
  private static final java.lang.String MODID;
    descriptor: Ljava/lang/String;
  private static final java.util.List<com.wartec.wartecmod.port.entity.WarTechEntityRegistration$RegistrationSpec> LEGACY_REGISTRATIONS;
    descriptor: Ljava/util/List;
  private com.wartec.wartecmod.port.entity.WarTechEntityRegistration();
    descriptor: ()V

  public static int registerAll(java.lang.Object, int);
    descriptor: (Ljava/lang/Object;I)I

  public static java.util.List<com.wartec.wartecmod.port.entity.WarTechEntityRegistration$RegistrationSpec> getLegacyRegistrations();
    descriptor: ()Ljava/util/List;

  private static com.wartec.wartecmod.port.entity.WarTechEntityRegistration$RegistrationSpec legacy(int, java.lang.String, java.lang.Class<? extends net.minecraft.entity.Entity>, int);
    descriptor: (ILjava/lang/String;Ljava/lang/Class;I)Lcom/wartec/wartecmod/port/entity/WarTechEntityRegistration$RegistrationSpec;

  private static com.wartec.wartecmod.port.entity.WarTechEntityRegistration$RegistrationSpec migration(int, java.lang.String, java.lang.Class<? extends net.minecraft.entity.Entity>, int, int);
    descriptor: (ILjava/lang/String;Ljava/lang/Class;II)Lcom/wartec/wartecmod/port/entity/WarTechEntityRegistration$RegistrationSpec;

  private static void register(com.wartec.wartecmod.port.entity.WarTechEntityRegistration$RegistrationSpec, java.lang.Object);
    descriptor: (Lcom/wartec/wartecmod/port/entity/WarTechEntityRegistration$RegistrationSpec;Ljava/lang/Object;)V

  static {};
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$PatriotLauncher extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$PatriotLauncher();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes$S400Launcher extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine {
  public com.wartec.wartecmod.port.gameplay.LegacyTileTypes$S400Launcher();
    descriptor: ()V
}
Compiled from "LegacyTileTypes.java"
public final class com.wartec.wartecmod.port.gameplay.LegacyTileTypes {
  private static final java.lang.String MODID;
    descriptor: Ljava/lang/String;
  private static final java.util.List<com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration> LEGACY_REGISTRATIONS;
    descriptor: Ljava/util/List;
  private com.wartec.wartecmod.port.gameplay.LegacyTileTypes();
    descriptor: ()V

  public static void registerAll();
    descriptor: ()V

  public static java.util.List<com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration> getLegacyRegistrations();
    descriptor: ()Ljava/util/List;

  public static com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine createMachine(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;

  public static com.wartec.wartecmod.port.gameplay.TileEntityWarTechVisual createVisual(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechVisual;

  private static java.lang.String normalize(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration machine(java.lang.String, java.lang.Class<? extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$TileRegistration;

  private static com.wartec.wartecmod.port.gameplay.LegacyTileTypes$TileRegistration visual(java.lang.String, java.lang.Class<? extends com.wartec.wartecmod.port.gameplay.TileEntityWarTechVisual>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)Lcom/wartec/wartecmod/port/gameplay/LegacyTileTypes$TileRegistration;

  static {};
    descriptor: ()V
}
Compiled from "TileEntityMissileSilo.java"
public final class com.wartec.wartecmod.port.gameplay.TileEntityMissileSilo extends com.wartec.wartecmod.port.integration.HbmPoweredTileEntity implements net.minecraft.inventory.IInventory,net.minecraft.util.ITickable {
  private final net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> items;
    descriptor: Lnet/minecraft/util/NonNullList;
  public net.minecraft.util.EnumFacing facing;
    descriptor: Lnet/minecraft/util/EnumFacing;
  public net.minecraft.util.math.BlockPos anchor;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos hatchPos;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos linkedStart;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public net.minecraft.util.math.BlockPos target;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  public int buildIndex;
    descriptor: I
  public int phase;
    descriptor: I
  public int phaseTicks;
    descriptor: I
  public int cooldown;
    descriptor: I
  private int dryIndex;
    descriptor: I
  private java.util.List<com.wartec.wartecmod.port.silo.SiloStructure$Cell> blueprint;
    descriptor: Ljava/util/List;
  private net.minecraft.entity.player.EntityPlayer builder;
    descriptor: Lnet/minecraft/entity/player/EntityPlayer;
  private java.util.UUID launchId;
    descriptor: Ljava/util/UUID;
  private java.util.UUID operationId;
    descriptor: Ljava/util/UUID;
  private java.util.UUID stepId;
    descriptor: Ljava/util/UUID;
  public java.lang.String status;
    descriptor: Ljava/lang/String;
  private boolean targetSet;
    descriptor: Z
  public long revision;
    descriptor: J
  private long targetRevision;
    descriptor: J
  public boolean builtStructure;
    descriptor: Z
  public boolean targetLoading;
    descriptor: Z
  private boolean launchReady;
    descriptor: Z
  private boolean defenseEnabled;
    descriptor: Z
  private boolean defenseRole;
    descriptor: Z
  private java.util.UUID defenseTarget;
    descriptor: Ljava/util/UUID;
  private int defenseTargetId;
    descriptor: I
  public boolean constructionLocked;
    descriptor: Z
  public int buildCredits;
    descriptor: I
  private net.minecraft.util.math.BlockPos rebuildController;
    descriptor: Lnet/minecraft/util/math/BlockPos;
  private net.minecraft.nbt.NBTTagCompound storedCore;
    descriptor: Lnet/minecraft/nbt/NBTTagCompound;
  private java.util.function.BooleanSupplier pendingTargetValid;
    descriptor: Ljava/util/function/BooleanSupplier;
  private long targetDeadline;
    descriptor: J
  private int lightMode;
    descriptor: I
  public com.wartec.wartecmod.port.gameplay.TileEntityMissileSilo();
    descriptor: ()V

  public boolean isDefenseEnabled();
    descriptor: ()Z

  public boolean isDefenseMissile();
    descriptor: ()Z

  public boolean isDefenseMode();
    descriptor: ()Z

  public long defenseKey();
    descriptor: ()J

  public boolean setDefenseEnabled(net.minecraft.entity.player.EntityPlayer, boolean);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Z)Z

  public boolean isLaunchReady();
    descriptor: ()Z

  public boolean payloadLocked();
    descriptor: ()Z

  public long getTargetRevision();
    descriptor: ()J

  public boolean isSite();
    descriptor: ()Z

  public boolean isStarter();
    descriptor: ()Z

  public com.wartec.wartecmod.port.gameplay.TileEntityMissileSilo core();
    descriptor: ()Lcom/wartec/wartecmod/port/gameplay/TileEntityMissileSilo;

  public void claim(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean mayUse(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public java.util.UUID instance();
    descriptor: ()Ljava/util/UUID;

  public java.util.UUID getLaunchId();
    descriptor: ()Ljava/util/UUID;

  public com.wartec.wartecmod.port.entity.StrategicSystemProfile system();
    descriptor: ()Lcom/wartec/wartecmod/port/entity/StrategicSystemProfile;

  public net.minecraft.nbt.NBTTagCompound commandDefenseTelemetry();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public static boolean missile(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  public boolean locked();
    descriptor: ()Z

  public boolean hasTarget();
    descriptor: ()Z

  public long getMaxPower();
    descriptor: ()J

  public void changed();
    descriptor: ()V

  public void tell(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)V

  public net.minecraft.util.math.BlockPos siteAnchor();
    descriptor: ()Lnet/minecraft/util/math/BlockPos;

  public java.lang.String checkSite();
    descriptor: ()Ljava/lang/String;

  private boolean canConstruct(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean build(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean reusableStructure();
    descriptor: ()Z

  private boolean consumeConstructionKit(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean renovate(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private void buildTick();
    descriptor: ()V

  public boolean findHatch();
    descriptor: ()Z

  public boolean program(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  public void importTarget(net.minecraft.entity.player.EntityPlayer, net.minecraft.inventory.Container);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/inventory/Container;)V

  public java.lang.String launchError();
    descriptor: ()Ljava/lang/String;

  public boolean setLaunchReady(net.minecraft.entity.player.EntityPlayer, boolean);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Z)Z

  private boolean readiness(boolean);
    descriptor: (Z)Z

  public boolean beginLaunch(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean begin(com.wartec.wartecmod.port.planning.PlanningCommand);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;)Z

  public void revokePlanning(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public boolean planningOrder(com.wartec.wartecmod.port.planning.PlanningCommand, com.wartec.wartecmod.port.planning.AttackOperation$Action, net.minecraft.util.math.BlockPos);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;Lcom/wartec/wartecmod/port/planning/AttackOperation$Action;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean shaftClear(boolean);
    descriptor: (Z)Z

  public void func_73660_a();
    descriptor: ()V

  private void launchSound(java.lang.String, float, float);
    descriptor: (Ljava/lang/String;FF)V

  private void abort(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  private void defenseTick();
    descriptor: ()V

  private void launchDefense();
    descriptor: ()V

  private void charge();
    descriptor: ()V

  public void closeHatch(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public double func_145833_n();
    descriptor: ()D

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_191420_l();
    descriptor: ()Z

  public net.minecraft.item.ItemStack func_70301_a(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70298_a(int, int);
    descriptor: (II)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70304_b(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public void func_70299_a(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)V

  public int func_70297_j_();
    descriptor: ()I

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_174889_b(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void func_174886_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public int func_174887_a_(int);
    descriptor: (I)I

  public void func_174885_b(int, int);
    descriptor: (II)V

  public int func_174890_g();
    descriptor: ()I

  public void func_174888_l();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public boolean func_145818_k_();
    descriptor: ()Z

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private static boolean lambda$shaftClear$3(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void lambda$importTarget$2(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$importTarget$1(java.util.function.BooleanSupplier);
    descriptor: (Ljava/util/function/BooleanSupplier;)Z

  private boolean lambda$importTarget$0(net.minecraft.entity.player.EntityPlayer, net.minecraft.inventory.Container, long, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/inventory/Container;JLnet/minecraft/item/ItemStack;)Z
}
Compiled from "TileEntityWarTechMachine.java"
public class com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine extends com.wartec.wartecmod.port.integration.PoweredAirDefenseTileEntity implements net.minecraft.inventory.IInventory {
  private final net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> inventory;
    descriptor: Lnet/minecraft/util/NonNullList;
  private boolean crewBlocked;
    descriptor: Z
  private boolean relayEnabled;
    descriptor: Z
  private boolean relayOnline;
    descriptor: Z
  private int linkedRelays;
    descriptor: I
  private int networkLaunchCooldown;
    descriptor: I
  private int openingAnimation;
    descriptor: I
  private boolean open;
    descriptor: Z
  private int shoot;
    descriptor: I
  private int pendingTargetEntityId;
    descriptor: I
  private boolean structureFormed;
    descriptor: Z
  private int warmup;
    descriptor: I
  private boolean alarmActive;
    descriptor: Z
  private int clientRadarContacts;
    descriptor: I
  private final int[] radarBlips;
    descriptor: [I
  private long manualGeranRequest;
    descriptor: J
  private boolean manualGeranPending;
    descriptor: Z
  private boolean samAutoFire;
    descriptor: Z
  private int clientSamRadars;
    descriptor: I
  private boolean samEnabled;
    descriptor: Z
  private boolean samClientInitialized;
    descriptor: Z
  private int samDeployment;
    descriptor: I
  private int samChannel;
    descriptor: I
  private int samNextChannel;
    descriptor: I
  private int samCap;
    descriptor: I
  private int samHold;
    descriptor: I
  private int samShownChannel;
    descriptor: I
  private float samYaw;
    descriptor: F
  private float samShownDeployment;
    descriptor: F
  private float samPreviousDeployment;
    descriptor: F
  private float samShownYaw;
    descriptor: F
  private float samPreviousYaw;
    descriptor: F
  private float samShownCap;
    descriptor: F
  private float samPreviousCap;
    descriptor: F
  public com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine();
    descriptor: ()V

  public boolean isCrewBlocked();
    descriptor: ()Z

  public boolean isSamAutoFire();
    descriptor: ()Z

  public int getSamNetworkRadars();
    descriptor: ()I

  public void setClientSamNetwork(int, boolean);
    descriptor: (IZ)V

  public int getSamAmmoCount();
    descriptor: ()I

  public int getCommandRadarId();
    descriptor: ()I

  public int getCommandDefenseTier();
    descriptor: ()I

  public long getCommandLaunchPower(boolean);
    descriptor: (Z)J

  public int getCommandRadarRange();
    descriptor: ()I

  public net.minecraft.nbt.NBTTagCompound commandDefenseTelemetry();
    descriptor: ()Lnet/minecraft/nbt/NBTTagCompound;

  public static boolean isSamAmmo(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  public boolean isAnimatedSam();
    descriptor: ()Z

  private boolean isPatriotSam();
    descriptor: ()Z

  public boolean isSamEnabled();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public int getSamChannel();
    descriptor: ()I

  public void setClientSamState(boolean, int);
    descriptor: (ZI)V

  public float getSamDeployment(float);
    descriptor: (F)F

  public float getSamYaw(float);
    descriptor: (F)F

  public float getSamCap(float);
    descriptor: (F)F

  private void tickSamClient();
    descriptor: ()V

  public boolean isRemoteDefenseNode();
    descriptor: ()Z

  public void onLoad();
    descriptor: ()V

  public void func_73660_a();
    descriptor: ()V

  public long getMaxPower();
    descriptor: ()J

  protected double getRadarHorizontalRange();
    descriptor: ()D

  protected double getRadarVerticalRange();
    descriptor: ()D

  protected long getRadarEnergyUsePerTick();
    descriptor: ()J

  protected boolean updateRadarPowerAndGate();
    descriptor: ()Z

  protected int getRadarScanIntervalTicks();
    descriptor: ()I

  protected double getRadarSensorOffset();
    descriptor: ()D

  protected long getEngagementEnergyCost();
    descriptor: ()J

  protected int getEngagementCooldownTicks();
    descriptor: ()I

  protected boolean engageTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  protected void afterRadarTick();
    descriptor: ()V

  private void tickNetworkLauncher();
    descriptor: ()V

  private void tickSam();
    descriptor: ()V

  private void tickOpeningCycle();
    descriptor: ()V

  public void requestLaunch();
    descriptor: ()V

  private int loadedInterceptorTier();
    descriptor: ()I

  private int interceptorTierForTarget(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private int loadedInterceptorSlot(int);
    descriptor: (I)I

  private int radarId();
    descriptor: ()I

  private long launcherKey();
    descriptor: ()J

  protected boolean isValidRadarTarget(net.minecraft.entity.Entity, com.hbm.api.entity.IRadarDetectable$RadarTargetType);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/hbm/api/entity/IRadarDetectable$RadarTargetType;)Z

  private boolean isLauncher();
    descriptor: ()Z

  private boolean isRadarMachine();
    descriptor: ()Z

  public java.lang.String getLegacyMachineName();
    descriptor: ()Ljava/lang/String;

  public boolean isCommunicationRelay();
    descriptor: ()Z

  public boolean isStrategicRadar();
    descriptor: ()Z

  public boolean isVlsExhaust();
    descriptor: ()Z

  public boolean isBallisticLauncher();
    descriptor: ()Z

  public boolean isGeranLauncher();
    descriptor: ()Z

  public boolean isLaunchTube();
    descriptor: ()Z

  public boolean isAirRaidRelay();
    descriptor: ()Z

  private boolean hasOpeningCycle();
    descriptor: ()Z

  public int getLinkedRelays();
    descriptor: ()I

  public boolean isRelayEnabled();
    descriptor: ()Z

  public boolean isRelayOnline();
    descriptor: ()Z

  public boolean isAlarmActive();
    descriptor: ()Z

  public int getOpeningAnimation();
    descriptor: ()I

  public boolean isOpen();
    descriptor: ()Z

  public int getLaunchCountdown();
    descriptor: ()I

  public boolean isStructureFormed();
    descriptor: ()Z

  public void setStructureFormed(boolean);
    descriptor: (Z)V

  public int getWarmupPercent();
    descriptor: ()I

  public int getDisplayedRadarContacts();
    descriptor: ()I

  protected void onRadarContactsUpdated(java.util.List<com.wartec.wartecmod.port.integration.HbmRadarScanner$RadarContact>);
    descriptor: (Ljava/util/List;)V

  public int getRadarBlipCount();
    descriptor: ()I

  public int getRadarBlip(int);
    descriptor: (I)I

  public void setClientRadarBlip(int, int);
    descriptor: (II)V

  public void setClientLegacyState(int, int, int, int, int, int, int, int, int, int, int, int);
    descriptor: (IIIIIIIIIIII)V

  public boolean handleLegacyGuiAction(int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean planningLaunch(com.wartec.wartecmod.port.planning.PlanningCommand, net.minecraft.util.math.BlockPos);
    descriptor: (Lcom/wartec/wartecmod/port/planning/PlanningCommand;Lnet/minecraft/util/math/BlockPos;)Z

  public boolean launchLoadedMissile(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean launchFromDetonator(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean mayRemoteLaunch(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean launchFromDetonator(net.minecraft.entity.player.EntityPlayer, java.util.function.BooleanSupplier, java.util.function.Consumer<java.lang.Boolean>);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/util/function/BooleanSupplier;Ljava/util/function/Consumer;)Z

  public boolean launchAtCoordinates(int, int, net.minecraft.entity.player.EntityPlayer);
    descriptor: (IILnet/minecraft/entity/player/EntityPlayer;)Z

  private boolean launchLoadedMissile(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private boolean launchContractMissile(com.wartec.wartecmod.items.IMissileSpawningItem, net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lcom/wartec/wartecmod/items/IMissileSpawningItem;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private net.minecraft.entity.Entity constructContractMissile(java.lang.Class<? extends net.minecraft.entity.Entity>, net.minecraft.util.math.BlockPos, com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine) throws java.lang.ReflectiveOperationException;
    descriptor: (Ljava/lang/Class;Lnet/minecraft/util/math/BlockPos;Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;)Lnet/minecraft/entity/Entity;

  private boolean isProfileAccepted(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)Z

  private boolean requiresDesignator(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)Z

  private long requiredLaunchPower(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)J

  private long consumedLaunchPower(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)J

  private void finishMissileLaunch(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)V

  private void finishMissileLaunch(com.wartec.wartecmod.port.content.MissileProfile, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;Z)V

  private com.wartec.wartecmod.port.gameplay.TileEntityWarTechMachine findConnectedVlsExhaust();
    descriptor: ()Lcom/wartec/wartecmod/port/gameplay/TileEntityWarTechMachine;

  private static long packXZ(int, int);
    descriptor: (II)J

  public boolean launchGeranRemote(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  private java.lang.String manualGeranError(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Ljava/lang/String;

  private boolean geranTargetInRange(net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/BlockPos;)Z

  private static boolean isGeranAmmo(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)Z

  private boolean launchGeranRemote(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)Z

  private static boolean tellGeranFailure(net.minecraft.entity.player.EntityPlayer, java.lang.String);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;)Z

  private void chargeFromBattery();
    descriptor: ()V

  private void updateAirRaidAlarm();
    descriptor: ()V

  public void shutdownStrategicRadar();
    descriptor: ()V

  private java.lang.String blockName();
    descriptor: ()Ljava/lang/String;

  public void func_145843_s();
    descriptor: ()V

  public void onChunkUnload();
    descriptor: ()V

  private void disconnectNetworkServices();
    descriptor: ()V

  public net.minecraft.nbt.NBTTagCompound func_189515_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;

  public void func_145839_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private void writeLegacyInventory(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private void readLegacyInventory(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_191420_l();
    descriptor: ()Z

  public net.minecraft.item.ItemStack func_70301_a(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70298_a(int, int);
    descriptor: (II)Lnet/minecraft/item/ItemStack;

  public net.minecraft.item.ItemStack func_70304_b(int);
    descriptor: (I)Lnet/minecraft/item/ItemStack;

  public void func_70299_a(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)V

  private void syncInventoryState();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public boolean func_145818_k_();
    descriptor: ()Z

  public net.minecraft.util.text.ITextComponent func_145748_c_();
    descriptor: ()Lnet/minecraft/util/text/ITextComponent;

  public int func_70297_j_();
    descriptor: ()I

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_174889_b(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void func_174886_c(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean func_94041_b(int, net.minecraft.item.ItemStack);
    descriptor: (ILnet/minecraft/item/ItemStack;)Z

  public int func_174887_a_(int);
    descriptor: (I)I

  public void func_174885_b(int, int);
    descriptor: (II)V

  public int func_174890_g();
    descriptor: ()I

  public void func_174888_l();
    descriptor: ()V

  private void lambda$launchGeranRemote$7(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$launchGeranRemote$6(long, net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack, long);
    descriptor: (JLnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;J)Z

  private boolean lambda$launchFromDetonator$5(java.util.function.BooleanSupplier, net.minecraft.util.math.Vec3d[], net.minecraft.item.ItemStack, boolean[], java.util.function.Consumer);
    descriptor: (Ljava/util/function/BooleanSupplier;[Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/item/ItemStack;[ZLjava/util/function/Consumer;)Z

  private static void lambda$null$4(net.minecraft.util.math.Vec3d[], net.minecraft.util.math.Vec3d);
    descriptor: ([Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)V

  private boolean lambda$launchFromDetonator$3(java.util.function.BooleanSupplier, net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack);
    descriptor: (Ljava/util/function/BooleanSupplier;Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z

  private static void lambda$launchFromDetonator$2(java.lang.Boolean);
    descriptor: (Ljava/lang/Boolean;)V

  private static boolean lambda$launchFromDetonator$1();
    descriptor: ()Z

  private boolean lambda$tickNetworkLauncher$0(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z
}
Compiled from "MissileTrackingService.java"
public final class com.wartec.wartecmod.port.network.MissileTrackingService {
  private static final double PROTECTED_RADIUS;
    descriptor: D
  private static final double CLOSE_THREAT_RADIUS;
    descriptor: D
  private static final double MAX_CPA_TIME;
    descriptor: D
  private static final long TRACK_TIMEOUT;
    descriptor: J
  private static final long RESERVATION_TIME;
    descriptor: J
  private static final long RADAR_TIMEOUT;
    descriptor: J
  private static final long COMMAND_TIMEOUT;
    descriptor: J
  private static final long LAUNCHER_TIMEOUT;
    descriptor: J
  private static final long COMMUNICATION_RELAY_TIMEOUT;
    descriptor: J
  private static final double RADAR_NETWORK_RANGE;
    descriptor: D
  private static final double COMMAND_RADAR_LINK_RANGE;
    descriptor: D
  private static final double COMMAND_LAUNCHER_LINK_RANGE;
    descriptor: D
  public static final double COMMUNICATION_RELAY_RANGE;
    descriptor: D
  private static final int MAX_COMMUNICATION_RELAYS;
    descriptor: I
  private static final int TIER_3_TRACK_ESTABLISHMENT_TICKS;
    descriptor: I
  private static final double TIER_3_MIN_RADAR_ALTITUDE;
    descriptor: D
  public static final int FACTION_NODE_RADAR;
    descriptor: I
  public static final int FACTION_NODE_STRATEGIC_RADAR;
    descriptor: I
  public static final int FACTION_NODE_LAUNCHER;
    descriptor: I
  public static final int FACTION_NODE_COMMAND;
    descriptor: I
  public static final int FACTION_NODE_RELAY;
    descriptor: I
  public static final int FACTION_CONTACT_UNKNOWN;
    descriptor: I
  public static final int FACTION_CONTACT_MISSILE;
    descriptor: I
  public static final int FACTION_CONTACT_AIRCRAFT;
    descriptor: I
  public static final int FACTION_CONTACT_HEAVY_AIRCRAFT;
    descriptor: I
  public static final int FACTION_CONTACT_BALLISTIC;
    descriptor: I
  public static final int FACTION_CONTACT_DRONE;
    descriptor: I
  public static final int FACTION_CONTACT_ARTILLERY_ROCKET;
    descriptor: I
  private static final int MAX_FACTION_NODES;
    descriptor: I
  private static final int MAX_FACTION_CONTACTS;
    descriptor: I
  private static final int MAX_FACTION_SECTORS;
    descriptor: I
  private static final int HBM_ARTILLERY_NONE;
    descriptor: I
  private static final int HBM_ARTILLERY_SHELL;
    descriptor: I
  private static final int HBM_ARTILLERY_ROCKET;
    descriptor: I
  private static final double ARTILLERY_SHELL_INTERCEPT_RANGE;
    descriptor: D
  private static final double ARTILLERY_IFF_INFERENCE_RANGE;
    descriptor: D
  private static final double HEAVY_HENRY_TIER_ONE_RANGE;
    descriptor: D
  private static final java.util.Map<net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks> WORLDS;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, com.wartec.wartecmod.port.network.MissileTrackingService$CoordinateFields> COORDINATE_FIELDS;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, java.lang.Integer> HBM_ARTILLERY_TYPES;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, com.wartec.wartecmod.port.network.MissileTrackingService$RocketTypeAccess> HBM_ROCKET_TYPE_ACCESS;
    descriptor: Ljava/util/Map;
  private com.wartec.wartecmod.port.network.MissileTrackingService();
    descriptor: ()V

  public static void reportReconContact(net.minecraft.world.World, java.lang.String, net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/entity/Entity;F)V

  public static void registerLaunch(net.minecraft.entity.Entity, double, double, double, int, int);
    descriptor: (Lnet/minecraft/entity/Entity;DDDII)V

  public static void registerLaunch(net.minecraft.entity.Entity, double, double, double, int, int, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;DDDIILjava/lang/String;)V

  public static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long);
    descriptor: (Lnet/minecraft/world/World;DDDIDJ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findCloseThreat(net.minecraft.world.World, double, double, double, int, double, long);
    descriptor: (Lnet/minecraft/world/World;DDDIDJ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findCloseThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findPointDefenseThreat(net.minecraft.world.World, double, double, double, double);
    descriptor: (Lnet/minecraft/world/World;DDDD)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findPointDefenseThreat(net.minecraft.world.World, double, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDDLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findAirInterceptTarget(net.minecraft.world.World, double, double, double, double, java.lang.String, long);
    descriptor: (Lnet/minecraft/world/World;DDDDLjava/lang/String;J)Lnet/minecraft/entity/Entity;

  public static boolean isAirInterceptable(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static boolean isFlyingAircraft(com.wartec.wartecmod.port.entity.EntityWarTechAircraft);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechAircraft;)Z

  private static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, boolean, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJZLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static boolean hasDefenseContact(net.minecraft.world.World, net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Ljava/lang/String;Z)Z

  public static net.minecraft.entity.Entity findTrackingThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, int, boolean);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findLaunchThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, boolean, int, java.util.function.Predicate<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;ZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;

  private static net.minecraft.entity.Entity selectDefenseThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, int, boolean, int, java.util.function.Predicate<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findUnassignedThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  private static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, boolean, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;DDDIDJZLjava/lang/String;Z)Lnet/minecraft/entity/Entity;

  public static void updateLauncherPresence(net.minecraft.world.World, double, double, double, int, long);
    descriptor: (Lnet/minecraft/world/World;DDDIJ)V

  public static void updateLauncherPresence(net.minecraft.world.World, double, double, double, int, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIJLjava/lang/String;)V

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double);
    descriptor: (Lnet/minecraft/world/World;IDDDDD)I

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDI)I

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I

  public static int updateStrategicRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I

  private static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int, boolean);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;IZ)I

  public static boolean isStrategicRadarTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static void removeRadar(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  public static int[] getRadarBlips(net.minecraft.world.World, int, double, double, int);
    descriptor: (Lnet/minecraft/world/World;IDDI)[I

  private static int clampSignedShort(int);
    descriptor: (I)I

  public static com.wartec.wartecmod.port.network.MissileTrackingService$FactionContact[] getPlanningContacts(net.minecraft.world.World, java.lang.String, double, double);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;DD)[Lcom/wartec/wartecmod/port/network/MissileTrackingService$FactionContact;

  public static com.wartec.wartecmod.port.network.MissileTrackingService$FactionSnapshot getFactionSnapshot(net.minecraft.world.World, java.lang.String, double, double);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;DD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$FactionSnapshot;

  private static int classifyFactionContact(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static com.wartec.wartecmod.port.network.MissileTrackingService$CommandSnapshot updateCommandPost(net.minecraft.world.World, int, double, double, double);
    descriptor: (Lnet/minecraft/world/World;IDDD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandSnapshot;

  public static com.wartec.wartecmod.port.network.MissileTrackingService$CommandSnapshot updateCommandPost(net.minecraft.world.World, int, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;IDDDLjava/lang/String;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandSnapshot;

  public static void removeCommandPost(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  public static long communicationRelayKey(int, int, int);
    descriptor: (III)J

  public static void updateCommunicationRelay(net.minecraft.world.World, long, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;JDDDLjava/lang/String;)V

  public static void removeCommunicationRelay(net.minecraft.world.World, long);
    descriptor: (Lnet/minecraft/world/World;J)V

  public static boolean hasNetworkAlarm(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)Z

  public static int countLinkedCommunicationRelays(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)I

  private static void updateLauncher(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long, double, double, double, int, java.lang.String, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;JDDDILjava/lang/String;J)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation findLinkedCommand(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation findLinkedCommand(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJLjava/lang/String;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;

  private static boolean hasCommandRadarContact(com.wartec.wartecmod.port.network.MissileTrackingService$Track, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;J)Z

  private static boolean isRadarLinkedToCommand(com.wartec.wartecmod.port.network.MissileTrackingService$RadarStation, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$RadarStation;Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)Z

  private static boolean endpointsConnected(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, double, double, double, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDDDDLjava/lang/String;JD)Z

  private static java.util.List<com.wartec.wartecmod.port.network.MissileTrackingService$CommunicationRelay> collectReachableRelays(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, java.lang.String, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDLjava/lang/String;J)Ljava/util/List;

  private static double distanceSquared(double, double, double, double, double, double);
    descriptor: (DDDDDD)D

  private static java.lang.String normalizeTeam(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String findNetworkTeamNear(net.minecraft.world.World, double, double, double);
    descriptor: (Lnet/minecraft/world/World;DDD)Ljava/lang/String;

  private static boolean isFriendlyTrack(java.lang.String, com.wartec.wartecmod.port.network.MissileTrackingService$Track);
    descriptor: (Ljava/lang/String;Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;)Z

  private static java.lang.String findNetworkTeamNear(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Ljava/lang/String;

  public static int linkedRadarCount(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)I

  private static boolean hasLinkedRadarContact(com.wartec.wartecmod.port.network.MissileTrackingService$Track, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJLjava/lang/String;)Z

  private static void expireRadars(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  private static void expireNetworkNodes(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  public static boolean isBallisticTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static int getThreatTier(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static boolean isHbmArtilleryTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmArtilleryShell(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmArtilleryRocket(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmHeavyArtilleryRocket(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean canInterceptorEngage(net.minecraft.entity.Entity, int, double);
    descriptor: (Lnet/minecraft/entity/Entity;ID)Z

  public static void assignProjectileTeam(net.minecraft.entity.Entity, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/lang/String;)V

  public static void assignNewestArtilleryProjectile(net.minecraft.world.World, double, double, double, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;Z)V

  public static boolean isDroneTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean tryReserve(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)Z

  public static void confirmReservation(net.minecraft.world.World, int, long, int);
    descriptor: (Lnet/minecraft/world/World;IJI)V

  public static void releaseReservation(net.minecraft.world.World, int, int);
    descriptor: (Lnet/minecraft/world/World;II)V

  public static void releaseReservation(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)V

  public static void deferTarget(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  private static void deferTarget(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, java.lang.Integer);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Ljava/lang/Integer;)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Threat evaluateThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDJ)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Threat;

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Threat evaluateThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDJD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Threat;

  private static boolean isLocalOutbound(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, boolean, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDZJ)Z

  private static boolean confirmThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, long, long, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;JJZ)Z

  private static void clearThreatState(com.wartec.wartecmod.port.network.MissileTrackingService$Track, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;J)V

  private static void refresh(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Track getOrCreateTrack(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, net.minecraft.entity.Entity, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Lnet/minecraft/entity/Entity;J)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;

  private static void updateTrackFromEntity(com.wartec.wartecmod.port.network.MissileTrackingService$Track, net.minecraft.entity.Entity, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lnet/minecraft/entity/Entity;J)V

  private static void readCoordinates(com.wartec.wartecmod.port.network.MissileTrackingService$Track, net.minecraft.entity.Entity);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lnet/minecraft/entity/Entity;)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CoordinateFields getCoordinateFields(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CoordinateFields;

  private static java.lang.reflect.Field findField(java.lang.Class<?>, java.lang.String);
    descriptor: (Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/reflect/Field;

  private static int getTargetTier(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static int getHbmArtilleryType(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static com.wartec.wartecmod.port.network.MissileTrackingService$RocketTypeAccess getRocketTypeAccess(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$RocketTypeAccess;

  private static java.lang.String findArtilleryLaunchTeamNear(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Ljava/lang/String;

  public static boolean holdReservation(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)Z

  public static net.minecraft.nbt.NBTTagCompound reservationInfo(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/nbt/NBTTagCompound;

  public static boolean threatensBattery(net.minecraft.world.World, int, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/world/World;ILnet/minecraft/util/math/Vec3d;D)Z

  private static int applyRadarActivationEnvelope(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private static com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks getWorldTracks(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;

  private static void expireReservations(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  public static void updatePlanningHubs(net.minecraft.world.World, java.util.Set<java.lang.String>);
    descriptor: (Lnet/minecraft/world/World;Ljava/util/Set;)V

  public static boolean hasPlanningHub(net.minecraft.world.World, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;)Z

  private static boolean hubLink(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, double, double, double, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDDDDLjava/lang/String;JD)Z

  private static boolean localEndpoint(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDLcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;Ljava/lang/String;JD)Z

  private static double lambda$updateRadarSweep$2(double, double, double, com.wartec.wartecmod.port.network.MissileTrackingService$Track);
    descriptor: (DDDLcom/wartec/wartecmod/port/network/MissileTrackingService$Track;)D

  private static boolean lambda$findLaunchThreat$1(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static double lambda$findPointDefenseThreat$0(double, double, double, net.minecraft.entity.Entity);
    descriptor: (DDDLnet/minecraft/entity/Entity;)D

  static {};
    descriptor: ()V
}
Compiled from "ClientProxy.java"
public final class com.wartec.wartecmod.port.proxy.ClientProxy extends com.wartec.wartecmod.port.proxy.CommonProxy {
  public com.wartec.wartecmod.port.proxy.ClientProxy();
    descriptor: ()V

  public void acceptModOptions(com.wartec.wartecmod.port.network.WarTechOptionsState);
    descriptor: (Lcom/wartec/wartecmod/port/network/WarTechOptionsState;)V

  public void infantryEvent(com.wartec.wartecmod.port.infantry.InfantryEventMessage);
    descriptor: (Lcom/wartec/wartecmod/port/infantry/InfantryEventMessage;)V

  public void acceptGarrisonPlacement(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void spawnCruiseVisualEvent(com.wartec.wartecmod.port.network.CruiseVisualEventMessage);
    descriptor: (Lcom/wartec/wartecmod/port/network/CruiseVisualEventMessage;)V

  public void updateCruiseTrail(com.wartec.wartecmod.port.entity.EntityCustomCruise);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityCustomCruise;)V

  public void spawnLegacyMushroomEffect(double, double, double, float);
    descriptor: (DDDF)V

  public void spawnLegacyKeroseneTrail(double, double, double, double, double, double);
    descriptor: (DDDDDD)V

  public void openIffSelector();
    descriptor: ()V

  public void openCruiseProgrammer(net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/util/EnumHand;)V

  public void openGuideBook(net.minecraft.entity.player.EntityPlayer, net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)V

  public void openUavReconReport(java.lang.String, com.wartec.wartecmod.port.uav.UavReconReport);
    descriptor: (Ljava/lang/String;Lcom/wartec/wartecmod/port/uav/UavReconReport;)V

  public void preInit();
    descriptor: ()V

  public void acceptPlanningSnapshot(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void acceptGarrisonSnapshot(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public java.lang.Object createControlGui(int, net.minecraft.entity.player.EntityPlayer, net.minecraft.world.World, int, int, int);
    descriptor: (ILnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)Ljava/lang/Object;

  private static void lambda$acceptGarrisonSnapshot$4(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private static void lambda$spawnCruiseVisualEvent$3(com.wartec.wartecmod.port.network.CruiseVisualEventMessage);
    descriptor: (Lcom/wartec/wartecmod/port/network/CruiseVisualEventMessage;)V

  private static void lambda$acceptGarrisonPlacement$2(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  private static void lambda$infantryEvent$1(com.wartec.wartecmod.port.infantry.InfantryEventMessage);
    descriptor: (Lcom/wartec/wartecmod/port/infantry/InfantryEventMessage;)V

  private static void lambda$acceptModOptions$0(com.wartec.wartecmod.port.network.WarTechOptionsState);
    descriptor: (Lcom/wartec/wartecmod/port/network/WarTechOptionsState;)V
}
```

### WarTech contact, native envelope and launch geometry

EntityModernVehicle.eligible delegates to MissileTrackingService.canInterceptorEngage, getThreatTier and hasDefenseContact, then AirDefenseFireControl.canLaunch. Bytecode is retained in wartechJar-bytecode.txt and wartech-contact-bytecode.txt under .gradle/layered-air-defense.
```text
Compiled from "MissileTrackingService.java"
public final class com.wartec.wartecmod.port.network.MissileTrackingService {
  private static final double PROTECTED_RADIUS;
    descriptor: D
  private static final double CLOSE_THREAT_RADIUS;
    descriptor: D
  private static final double MAX_CPA_TIME;
    descriptor: D
  private static final long TRACK_TIMEOUT;
    descriptor: J
  private static final long RESERVATION_TIME;
    descriptor: J
  private static final long RADAR_TIMEOUT;
    descriptor: J
  private static final long COMMAND_TIMEOUT;
    descriptor: J
  private static final long LAUNCHER_TIMEOUT;
    descriptor: J
  private static final long COMMUNICATION_RELAY_TIMEOUT;
    descriptor: J
  private static final double RADAR_NETWORK_RANGE;
    descriptor: D
  private static final double COMMAND_RADAR_LINK_RANGE;
    descriptor: D
  private static final double COMMAND_LAUNCHER_LINK_RANGE;
    descriptor: D
  public static final double COMMUNICATION_RELAY_RANGE;
    descriptor: D
  private static final int MAX_COMMUNICATION_RELAYS;
    descriptor: I
  private static final int TIER_3_TRACK_ESTABLISHMENT_TICKS;
    descriptor: I
  private static final double TIER_3_MIN_RADAR_ALTITUDE;
    descriptor: D
  public static final int FACTION_NODE_RADAR;
    descriptor: I
  public static final int FACTION_NODE_STRATEGIC_RADAR;
    descriptor: I
  public static final int FACTION_NODE_LAUNCHER;
    descriptor: I
  public static final int FACTION_NODE_COMMAND;
    descriptor: I
  public static final int FACTION_NODE_RELAY;
    descriptor: I
  public static final int FACTION_CONTACT_UNKNOWN;
    descriptor: I
  public static final int FACTION_CONTACT_MISSILE;
    descriptor: I
  public static final int FACTION_CONTACT_AIRCRAFT;
    descriptor: I
  public static final int FACTION_CONTACT_HEAVY_AIRCRAFT;
    descriptor: I
  public static final int FACTION_CONTACT_BALLISTIC;
    descriptor: I
  public static final int FACTION_CONTACT_DRONE;
    descriptor: I
  public static final int FACTION_CONTACT_ARTILLERY_ROCKET;
    descriptor: I
  private static final int MAX_FACTION_NODES;
    descriptor: I
  private static final int MAX_FACTION_CONTACTS;
    descriptor: I
  private static final int MAX_FACTION_SECTORS;
    descriptor: I
  private static final int HBM_ARTILLERY_NONE;
    descriptor: I
  private static final int HBM_ARTILLERY_SHELL;
    descriptor: I
  private static final int HBM_ARTILLERY_ROCKET;
    descriptor: I
  private static final double ARTILLERY_SHELL_INTERCEPT_RANGE;
    descriptor: D
  private static final double ARTILLERY_IFF_INFERENCE_RANGE;
    descriptor: D
  private static final double HEAVY_HENRY_TIER_ONE_RANGE;
    descriptor: D
  private static final java.util.Map<net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks> WORLDS;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, com.wartec.wartecmod.port.network.MissileTrackingService$CoordinateFields> COORDINATE_FIELDS;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, java.lang.Integer> HBM_ARTILLERY_TYPES;
    descriptor: Ljava/util/Map;
  private static final java.util.Map<java.lang.Class<?>, com.wartec.wartecmod.port.network.MissileTrackingService$RocketTypeAccess> HBM_ROCKET_TYPE_ACCESS;
    descriptor: Ljava/util/Map;
  private com.wartec.wartecmod.port.network.MissileTrackingService();
    descriptor: ()V

  public static void reportReconContact(net.minecraft.world.World, java.lang.String, net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/entity/Entity;F)V

  public static void registerLaunch(net.minecraft.entity.Entity, double, double, double, int, int);
    descriptor: (Lnet/minecraft/entity/Entity;DDDII)V

  public static void registerLaunch(net.minecraft.entity.Entity, double, double, double, int, int, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;DDDIILjava/lang/String;)V

  public static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long);
    descriptor: (Lnet/minecraft/world/World;DDDIDJ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findCloseThreat(net.minecraft.world.World, double, double, double, int, double, long);
    descriptor: (Lnet/minecraft/world/World;DDDIDJ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findCloseThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findPointDefenseThreat(net.minecraft.world.World, double, double, double, double);
    descriptor: (Lnet/minecraft/world/World;DDDD)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findPointDefenseThreat(net.minecraft.world.World, double, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDDLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findAirInterceptTarget(net.minecraft.world.World, double, double, double, double, java.lang.String, long);
    descriptor: (Lnet/minecraft/world/World;DDDDLjava/lang/String;J)Lnet/minecraft/entity/Entity;

  public static boolean isAirInterceptable(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static boolean isFlyingAircraft(com.wartec.wartecmod.port.entity.EntityWarTechAircraft);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityWarTechAircraft;)Z

  private static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, boolean, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJZLjava/lang/String;)Lnet/minecraft/entity/Entity;

  public static boolean hasDefenseContact(net.minecraft.world.World, net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;Ljava/lang/String;Z)Z

  public static net.minecraft.entity.Entity findTrackingThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, int, boolean);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZ)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findLaunchThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, boolean, int, java.util.function.Predicate<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;ZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;

  private static net.minecraft.entity.Entity selectDefenseThreat(net.minecraft.world.World, net.minecraft.util.math.Vec3d, int, double, long, java.lang.String, int, boolean, int, java.util.function.Predicate<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;IDJLjava/lang/String;IZILjava/util/function/Predicate;)Lnet/minecraft/entity/Entity;

  public static net.minecraft.entity.Entity findUnassignedThreat(net.minecraft.world.World, double, double, double, int, double, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIDJLjava/lang/String;)Lnet/minecraft/entity/Entity;

  private static net.minecraft.entity.Entity findThreat(net.minecraft.world.World, double, double, double, int, double, long, boolean, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;DDDIDJZLjava/lang/String;Z)Lnet/minecraft/entity/Entity;

  public static void updateLauncherPresence(net.minecraft.world.World, double, double, double, int, long);
    descriptor: (Lnet/minecraft/world/World;DDDIJ)V

  public static void updateLauncherPresence(net.minecraft.world.World, double, double, double, int, long, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDIJLjava/lang/String;)V

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double);
    descriptor: (Lnet/minecraft/world/World;IDDDDD)I

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDI)I

  public static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I

  public static int updateStrategicRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;I)I

  private static int updateRadarSweep(net.minecraft.world.World, int, double, double, double, double, double, int, java.lang.String, int, boolean);
    descriptor: (Lnet/minecraft/world/World;IDDDDDILjava/lang/String;IZ)I

  public static boolean isStrategicRadarTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static void removeRadar(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  public static int[] getRadarBlips(net.minecraft.world.World, int, double, double, int);
    descriptor: (Lnet/minecraft/world/World;IDDI)[I

  private static int clampSignedShort(int);
    descriptor: (I)I

  public static com.wartec.wartecmod.port.network.MissileTrackingService$FactionContact[] getPlanningContacts(net.minecraft.world.World, java.lang.String, double, double);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;DD)[Lcom/wartec/wartecmod/port/network/MissileTrackingService$FactionContact;

  public static com.wartec.wartecmod.port.network.MissileTrackingService$FactionSnapshot getFactionSnapshot(net.minecraft.world.World, java.lang.String, double, double);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;DD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$FactionSnapshot;

  private static int classifyFactionContact(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static com.wartec.wartecmod.port.network.MissileTrackingService$CommandSnapshot updateCommandPost(net.minecraft.world.World, int, double, double, double);
    descriptor: (Lnet/minecraft/world/World;IDDD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandSnapshot;

  public static com.wartec.wartecmod.port.network.MissileTrackingService$CommandSnapshot updateCommandPost(net.minecraft.world.World, int, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;IDDDLjava/lang/String;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandSnapshot;

  public static void removeCommandPost(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  public static long communicationRelayKey(int, int, int);
    descriptor: (III)J

  public static void updateCommunicationRelay(net.minecraft.world.World, long, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;JDDDLjava/lang/String;)V

  public static void removeCommunicationRelay(net.minecraft.world.World, long);
    descriptor: (Lnet/minecraft/world/World;J)V

  public static boolean hasNetworkAlarm(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)Z

  public static int countLinkedCommunicationRelays(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)I

  private static void updateLauncher(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long, double, double, double, int, java.lang.String, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;JDDDILjava/lang/String;J)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation findLinkedCommand(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation findLinkedCommand(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJLjava/lang/String;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;

  private static boolean hasCommandRadarContact(com.wartec.wartecmod.port.network.MissileTrackingService$Track, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;J)Z

  private static boolean isRadarLinkedToCommand(com.wartec.wartecmod.port.network.MissileTrackingService$RadarStation, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$RadarStation;Lcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)Z

  private static boolean endpointsConnected(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, double, double, double, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDDDDLjava/lang/String;JD)Z

  private static java.util.List<com.wartec.wartecmod.port.network.MissileTrackingService$CommunicationRelay> collectReachableRelays(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, java.lang.String, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDLjava/lang/String;J)Ljava/util/List;

  private static double distanceSquared(double, double, double, double, double, double);
    descriptor: (DDDDDD)D

  private static java.lang.String normalizeTeam(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public static java.lang.String findNetworkTeamNear(net.minecraft.world.World, double, double, double);
    descriptor: (Lnet/minecraft/world/World;DDD)Ljava/lang/String;

  private static boolean isFriendlyTrack(java.lang.String, com.wartec.wartecmod.port.network.MissileTrackingService$Track);
    descriptor: (Ljava/lang/String;Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;)Z

  private static java.lang.String findNetworkTeamNear(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Ljava/lang/String;

  public static int linkedRadarCount(net.minecraft.world.World, double, double, double, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;)I

  private static boolean hasLinkedRadarContact(com.wartec.wartecmod.port.network.MissileTrackingService$Track, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJLjava/lang/String;)Z

  private static void expireRadars(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  private static void expireNetworkNodes(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  public static boolean isBallisticTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static int getThreatTier(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static boolean isHbmArtilleryTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmArtilleryShell(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmArtilleryRocket(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean isHbmHeavyArtilleryRocket(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean canInterceptorEngage(net.minecraft.entity.Entity, int, double);
    descriptor: (Lnet/minecraft/entity/Entity;ID)Z

  public static void assignProjectileTeam(net.minecraft.entity.Entity, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/lang/String;)V

  public static void assignNewestArtilleryProjectile(net.minecraft.world.World, double, double, double, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/world/World;DDDLjava/lang/String;Z)V

  public static boolean isDroneTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public static boolean tryReserve(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)Z

  public static void confirmReservation(net.minecraft.world.World, int, long, int);
    descriptor: (Lnet/minecraft/world/World;IJI)V

  public static void releaseReservation(net.minecraft.world.World, int, int);
    descriptor: (Lnet/minecraft/world/World;II)V

  public static void releaseReservation(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)V

  public static void deferTarget(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)V

  private static void deferTarget(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, java.lang.Integer);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Ljava/lang/Integer;)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Threat evaluateThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDJ)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Threat;

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Threat evaluateThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDJD)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Threat;

  private static boolean isLocalOutbound(com.wartec.wartecmod.port.network.MissileTrackingService$Track, double, double, boolean, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;DDZJ)Z

  private static boolean confirmThreat(com.wartec.wartecmod.port.network.MissileTrackingService$Track, long, long, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;JJZ)Z

  private static void clearThreatState(com.wartec.wartecmod.port.network.MissileTrackingService$Track, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;J)V

  private static void refresh(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$Track getOrCreateTrack(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, net.minecraft.entity.Entity, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;Lnet/minecraft/entity/Entity;J)Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;

  private static void updateTrackFromEntity(com.wartec.wartecmod.port.network.MissileTrackingService$Track, net.minecraft.entity.Entity, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lnet/minecraft/entity/Entity;J)V

  private static void readCoordinates(com.wartec.wartecmod.port.network.MissileTrackingService$Track, net.minecraft.entity.Entity);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$Track;Lnet/minecraft/entity/Entity;)V

  private static com.wartec.wartecmod.port.network.MissileTrackingService$CoordinateFields getCoordinateFields(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$CoordinateFields;

  private static java.lang.reflect.Field findField(java.lang.Class<?>, java.lang.String);
    descriptor: (Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/reflect/Field;

  private static int getTargetTier(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static int getHbmArtilleryType(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  private static com.wartec.wartecmod.port.network.MissileTrackingService$RocketTypeAccess getRocketTypeAccess(java.lang.Class<?>);
    descriptor: (Ljava/lang/Class;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$RocketTypeAccess;

  private static java.lang.String findArtilleryLaunchTeamNear(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, long);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDJ)Ljava/lang/String;

  public static boolean holdReservation(net.minecraft.world.World, int, long);
    descriptor: (Lnet/minecraft/world/World;IJ)Z

  public static net.minecraft.nbt.NBTTagCompound reservationInfo(net.minecraft.world.World, int);
    descriptor: (Lnet/minecraft/world/World;I)Lnet/minecraft/nbt/NBTTagCompound;

  public static boolean threatensBattery(net.minecraft.world.World, int, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/world/World;ILnet/minecraft/util/math/Vec3d;D)Z

  private static int applyRadarActivationEnvelope(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private static com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks getWorldTracks(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;

  private static void expireReservations(net.minecraft.world.World, com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, long);
    descriptor: (Lnet/minecraft/world/World;Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;J)V

  public static void updatePlanningHubs(net.minecraft.world.World, java.util.Set<java.lang.String>);
    descriptor: (Lnet/minecraft/world/World;Ljava/util/Set;)V

  public static boolean hasPlanningHub(net.minecraft.world.World, java.lang.String);
    descriptor: (Lnet/minecraft/world/World;Ljava/lang/String;)Z

  private static boolean hubLink(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, double, double, double, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDDDDLjava/lang/String;JD)Z

  private static boolean localEndpoint(com.wartec.wartecmod.port.network.MissileTrackingService$WorldTracks, double, double, double, com.wartec.wartecmod.port.network.MissileTrackingService$CommandStation, java.lang.String, long, double);
    descriptor: (Lcom/wartec/wartecmod/port/network/MissileTrackingService$WorldTracks;DDDLcom/wartec/wartecmod/port/network/MissileTrackingService$CommandStation;Ljava/lang/String;JD)Z

  private static double lambda$updateRadarSweep$2(double, double, double, com.wartec.wartecmod.port.network.MissileTrackingService$Track);
    descriptor: (DDDLcom/wartec/wartecmod/port/network/MissileTrackingService$Track;)D

  private static boolean lambda$findLaunchThreat$1(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static double lambda$findPointDefenseThreat$0(double, double, double, net.minecraft.entity.Entity);
    descriptor: (DDDLnet/minecraft/entity/Entity;)D

  static {};
    descriptor: ()V
}
Compiled from "ModernLaunchGeometry.java"
public final class com.wartec.wartecmod.port.entity.ModernLaunchGeometry {
  public static final int BUK_CAP_STEP;
    descriptor: I
  private static final java.util.Map<java.lang.String, com.wartec.wartecmod.port.entity.AnimatedAssetScene> SCENES;
    descriptor: Ljava/util/Map;
  private static com.google.gson.JsonObject profiles;
    descriptor: Lcom/google/gson/JsonObject;
  public static int capDelay(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;I)I

  private com.wartec.wartecmod.port.entity.ModernLaunchGeometry();
    descriptor: ()V

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene scene(com.wartec.wartecmod.port.entity.ModernVehicleProfile);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  private static <T> T read(java.lang.String, java.lang.Class<T>);
    descriptor: (Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;

  public static com.wartec.wartecmod.port.entity.AnimatedAssetScene$Pose pose(com.wartec.wartecmod.port.entity.AnimatedAssetScene, com.wartec.wartecmod.port.entity.ModernVehicleProfile, float, float, int, float, float, double, double);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;FFIFFDD)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Pose;

  public static float[] quaternion(float, float, float);
    descriptor: (FFF)[F

  public static int find(com.wartec.wartecmod.port.entity.AnimatedAssetScene, java.lang.String);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;Ljava/lang/String;)I

  public static float[] rocketScale(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;I)[F

  public static com.wartec.wartecmod.port.entity.ModernLaunchGeometry$Shot shot(com.wartec.wartecmod.port.entity.EntityModernVehicle, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/EntityModernVehicle;I)Lcom/wartec/wartecmod/port/entity/ModernLaunchGeometry$Shot;

  public static float[] exitCurve(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;I)[F

  public static float[] unfoldCurve(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;I)[F

  private static float[] exitCurve(com.wartec.wartecmod.port.entity.ModernVehicleProfile, int, boolean);
    descriptor: (Lcom/wartec/wartecmod/port/entity/ModernVehicleProfile;IZ)[F

  private static boolean lambda$pose$3(java.lang.String, com.wartec.wartecmod.port.entity.AnimatedAssetScene$Node);
    descriptor: (Ljava/lang/String;Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Node;)Z

  private static boolean lambda$pose$2(com.wartec.wartecmod.port.entity.AnimatedAssetScene$Node);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Node;)Z

  private static boolean lambda$pose$1(com.wartec.wartecmod.port.entity.AnimatedAssetScene$Node);
    descriptor: (Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene$Node;)Z

  private static com.wartec.wartecmod.port.entity.AnimatedAssetScene lambda$scene$0(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/AnimatedAssetScene;

  static {};
    descriptor: ()V
}
Compiled from "ModernMissileProfile.java"
public final class com.wartec.wartecmod.port.entity.ModernMissileProfile extends java.lang.Enum<com.wartec.wartecmod.port.entity.ModernMissileProfile> {
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile FP5;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile FP7;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile S8000;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile GRAD;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile URAGAN;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile SMERCH;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static final com.wartec.wartecmod.port.entity.ModernMissileProfile HIMARS;
    descriptor: Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public final com.wartec.wartecmod.port.content.MissileProfile missile;
    descriptor: Lcom/wartec/wartecmod/port/content/MissileProfile;
  public final java.lang.String model;
    descriptor: Ljava/lang/String;
  public final double minimumRange;
    descriptor: D
  public final double commandRange;
    descriptor: D
  public final double speed;
    descriptor: D
  public final double cep;
    descriptor: D
  public final double length;
    descriptor: D
  public final double scale;
    descriptor: D
  public final float strength;
    descriptor: F
  public final boolean ballistic;
    descriptor: Z
  private static final com.wartec.wartecmod.port.entity.ModernMissileProfile[] $VALUES;
    descriptor: [Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;
  public static com.wartec.wartecmod.port.entity.ModernMissileProfile[] values();
    descriptor: ()[Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;

  public static com.wartec.wartecmod.port.entity.ModernMissileProfile valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;

  private com.wartec.wartecmod.port.entity.ModernMissileProfile(com.wartec.wartecmod.port.content.MissileProfile, java.lang.String, double, double, float, double, double, double, double, boolean);
    descriptor: (Ljava/lang/String;ILcom/wartec/wartecmod/port/content/MissileProfile;Ljava/lang/String;DDFDDDDZ)V

  public double pathBudget();
    descriptor: ()D

  public boolean accepts(double);
    descriptor: (D)Z

  public boolean isMlrs();
    descriptor: ()Z

  public static com.wartec.wartecmod.port.entity.ModernMissileProfile of(com.wartec.wartecmod.port.content.MissileProfile);
    descriptor: (Lcom/wartec/wartecmod/port/content/MissileProfile;)Lcom/wartec/wartecmod/port/entity/ModernMissileProfile;

  static {};
    descriptor: ()V
}
```

### Rebuilt McHeliCE YAML mapping unit-test boundary

The deobfuscated Java 8 API archive is McHeliCE-master/build/libs/mcheli-ce-1.5.1-dev.jar. SHA-256 1E9D32C8C4E83E94430611769E6B09028FD090206ED753073AFD447C566842A4. Command javap -p -s -classpath <archive> com.norwood.mcheli.helper.info.parsers.yaml.YamlParser verified the private mapping boundary used by the isolated parser test. Full Forge aircraft validation remains a runtime fixture requirement.
```text
>   private void mapToAircraft(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map<java.lang.String, java.lang.Object>);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map;)V
>   private void lambda$mapToAircraft$5(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map;)V
>   private void lambda$mapToAircraft$4(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.List, java.util.Map);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/List;Ljava/util/Map;)V
>   private void lambda$mapToAircraft$3(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map$Entry);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map$Entry;)V
>   private void lambda$mapToAircraft$2(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map$Entry);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map$Entry;)V
>   private void lambda$mapToAircraft$1(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map$Entry);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map$Entry;)V
>   private void lambda$mapToAircraft$0(com.norwood.mcheli.aircraft.MCH_AircraftInfo, java.util.Map);
      descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;Ljava/util/Map;)V
>   private static java.lang.String jvmdowngrader$concat$mapToAircraft$1(java.lang.String);
      descriptor: (Ljava/lang/String;)Ljava/lang/String;
>   private static java.lang.String jvmdowngrader$concat$mapToAircraft$2(java.lang.String);
      descriptor: (Ljava/lang/String;)Ljava/lang/String;
```

### Rebuilt radar-invisibility McHeliCE provider

Candidate archive D:/Forge Modding/McHeliCE-master/build/libs/mcheli-ce-1.5.1.jar. SHA-256 cb363df5f6dfbbb83bfd85519212b69c56c75c78c1ef4f5f66151ec82c98d50d. Complete provider test and packaging passed with 56 tests. The YAML unit test uses the verified mapping boundary. Full Forge aircraft validation remains pending. Command javap -p -s -classpath <archive> <classes below>.
```text
Compiled from "MCH_AircraftInfo.java"
public abstract class com.norwood.mcheli.aircraft.MCH_AircraftInfo extends com.norwood.mcheli.MCH_BaseInfo implements com.norwood.mcheli.helper.info.IItemContent {
  public final java.lang.String name;
    descriptor: Ljava/lang/String;
  public final java.util.List<net.minecraft.item.crafting.IRecipe> recipe;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet> weaponSetList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_SeatInfo> seatList;
    descriptor: Ljava/util/List;
  public final java.util.List<java.lang.Integer[]> exclusionSeatList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.hud.MCH_Hud> hudList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_BoundingBox> extraBoundingBox;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Wheel> wheels;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_SeatRackInfo> entityRackList;
    descriptor: Ljava/util/List;
  public final com.norwood.mcheli.aircraft.MCH_MobDropOption mobDropOption;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_MobDropOption;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RepellingHook> repellingHooks;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RideRack> rideRacks;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$ParticleSplash> particleSplashs;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$SearchLight> searchLights;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$CameraPosition> cameraPosition;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Hatch> hatchList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Camera> cameraList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon> partWeapon;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponBay> partWeaponBay;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponBay> partTurretWeaponBay;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Canopy> canopyList;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$LandingGear> landingGear;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Throttle> partThrottle;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$RotPart> partRotPart;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$TurretRotPart> partTurretRotPart;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$CrawlerTrack> partCrawlerTrack;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$TrackRoller> partTrackRoller;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWheel> partWheel;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWheel> partSteeringWheel;
    descriptor: Ljava/util/List;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Hatch> lightHatchList;
    descriptor: Ljava/util/List;
  private final java.util.List<java.lang.String> textureNameList;
    descriptor: Ljava/util/List;
  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Flare flare;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Flare;
  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Chaff chaff;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Chaff;
  public java.lang.String displayName;
    descriptor: Ljava/lang/String;
  public java.util.HashMap<java.lang.String, java.lang.String> displayNameLang;
    descriptor: Ljava/util/HashMap;
  public int itemID;
    descriptor: I
  public java.util.List<java.lang.String> recipeString;
    descriptor: Ljava/util/List;
  public boolean isShapedRecipe;
    descriptor: Z
  public java.lang.String category;
    descriptor: Ljava/lang/String;
  public boolean creativeOnly;
    descriptor: Z
  public boolean invulnerable;
    descriptor: Z
  public boolean isEnableGunnerMode;
    descriptor: Z
  public int cameraZoom;
    descriptor: I
  public boolean isEnableConcurrentGunnerMode;
    descriptor: Z
  public boolean isEnableNightVision;
    descriptor: Z
  public boolean isEnableEntityRadar;
    descriptor: Z
  public boolean isEnableEjectionSeat;
    descriptor: Z
  public boolean isEnableParachuting;
    descriptor: Z
  public float bodyHeight;
    descriptor: F
  public float bodyWidth;
    descriptor: F
  public boolean isFloat;
    descriptor: Z
  public float floatOffset;
    descriptor: F
  public float gravity;
    descriptor: F
  public float gravityInWater;
    descriptor: F
  public float weight;
    descriptor: F
  public float maximumExternalPayloadCapacity;
    descriptor: F
  public float externalPayloadMassLimit;
    descriptor: F
  public int maxHp;
    descriptor: I
  public float armorMinDamage;
    descriptor: F
  public float armorMaxDamage;
    descriptor: F
  public float armorDamageFactor;
    descriptor: F
  public boolean enableBack;
    descriptor: Z
  public int inventorySize;
    descriptor: I
  public boolean isUAV;
    descriptor: Z
  public boolean isSmallUAV;
    descriptor: Z
  public boolean isNewUAV;
    descriptor: Z
  public boolean isTargetDrone;
    descriptor: Z
  public int uavRange;
    descriptor: I
  public float autoPilotRot;
    descriptor: F
  public float onGroundPitch;
    descriptor: F
  public boolean canMoveOnGround;
    descriptor: Z
  public boolean canRotOnGround;
    descriptor: Z
  public com.norwood.mcheli.hud.MCH_Hud hudTvMissile;
    descriptor: Lcom/norwood/mcheli/hud/MCH_Hud;
  public float damageFactor;
    descriptor: F
  public float submergedDamageHeight;
    descriptor: F
  public boolean regeneration;
    descriptor: Z
  public int maxFuel;
    descriptor: I
  public float fuelConsumption;
    descriptor: F
  public float fuelSupplyRange;
    descriptor: F
  public java.lang.String fuelSupplyType;
    descriptor: Ljava/lang/String;
  public float ammoSupplyRange;
    descriptor: F
  public float repairOtherVehiclesRange;
    descriptor: F
  public int repairOtherVehiclesValue;
    descriptor: I
  public float stealth;
    descriptor: F
  public boolean radarInvisible;
    descriptor: Z
  public boolean canRide;
    descriptor: Z
  public float entityWidth;
    descriptor: F
  public float entityHeight;
    descriptor: F
  public float entityPitch;
    descriptor: F
  public float entityRoll;
    descriptor: F
  public float stepHeight;
    descriptor: F
  public int mobSeatNum;
    descriptor: I
  public int entityRackNum;
    descriptor: I
  public float rotorSpeed;
    descriptor: F
  public boolean enableSeaSurfaceParticle;
    descriptor: Z
  public float pivotTurnThrottle;
    descriptor: F
  public float trackRollerRot;
    descriptor: F
  public float partWheelRot;
    descriptor: F
  public float onGroundPitchFactor;
    descriptor: F
  public float onGroundRollFactor;
    descriptor: F
  public net.minecraft.util.math.Vec3d turretPosition;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public boolean defaultFreelook;
    descriptor: Z
  public net.minecraft.util.math.Vec3d unmountPosition;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public float thirdPersonDist;
    descriptor: F
  public float markerWidth;
    descriptor: F
  public float markerHeight;
    descriptor: F
  public float bbZmin;
    descriptor: F
  public float bbZmax;
    descriptor: F
  public float bbZ;
    descriptor: F
  public boolean alwaysCameraView;
    descriptor: Z
  public float cameraRotationSpeed;
    descriptor: F
  public float speed;
    descriptor: F
  public float motionFactor;
    descriptor: F
  public float mobilityYaw;
    descriptor: F
  public float mobilityPitch;
    descriptor: F
  public float mobilityRoll;
    descriptor: F
  public float mobilityYawOnGround;
    descriptor: F
  public float minRotationPitch;
    descriptor: F
  public float maxRotationPitch;
    descriptor: F
  public float minRotationRoll;
    descriptor: F
  public float maxRotationRoll;
    descriptor: F
  public boolean limitRotation;
    descriptor: Z
  public float throttleUpDown;
    descriptor: F
  public float throttleUpDownOnEntity;
    descriptor: F
  public int textureCount;
    descriptor: I
  public float particlesScale;
    descriptor: F
  public boolean hideEntity;
    descriptor: Z
  public boolean smoothShading;
    descriptor: Z
  public net.minecraft.util.ResourceLocation soundMove;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public float soundVolume;
    descriptor: F
  public float soundPitch;
    descriptor: F
  public float soundRange;
    descriptor: F
  public com.norwood.mcheli.helper.client.IModelCustom model;
    descriptor: Lcom/norwood/mcheli/helper/client/IModelCustom;
  public com.norwood.mcheli.RadarType radarType;
    descriptor: Lcom/norwood/mcheli/RadarType;
  public com.norwood.mcheli.RWRType rwrType;
    descriptor: Lcom/norwood/mcheli/RWRType;
  public java.lang.String nameOnModernAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnAdvancedAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnEarlyAARadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnModernASRadar;
    descriptor: Ljava/lang/String;
  public java.lang.String nameOnEarlyASRadar;
    descriptor: Ljava/lang/String;
  public float explosionSizeByCrash;
    descriptor: F
  public float throttleDownFactor;
    descriptor: F
  public int chaffUseTime;
    descriptor: I
  public int chaffWaitTime;
    descriptor: I
  public boolean enableMaintenance;
    descriptor: Z
  public int maintenanceUseTime;
    descriptor: I
  public int maintenanceWaitTime;
    descriptor: I
  public int engineShutdownThreshold;
    descriptor: I
  public int apsUseTime;
    descriptor: I
  public int apsWaitTime;
    descriptor: I
  public int apsRange;
    descriptor: I
  public boolean hasAPS;
    descriptor: Z
  public boolean hasRWR;
    descriptor: Z
  public boolean enableRadar;
    descriptor: Z
  public boolean passiveRadar;
    descriptor: Z
  public float radarMaxTargetRange;
    descriptor: F
  public float radarScanAzimuthDeg;
    descriptor: F
  public float radarPanelFillAlpha;
    descriptor: F
  public boolean radarFollowTurretYaw;
    descriptor: Z
  public float radarScanElevationDeg;
    descriptor: F
  public int radarScanTick;
    descriptor: I
  public float radarDetectChanceBase;
    descriptor: F
  public float radarGainNearFactor;
    descriptor: F
  public float radarGainFarFactor;
    descriptor: F
  public float radarRcsFrontFactor;
    descriptor: F
  public float radarRcsSideFactor;
    descriptor: F
  public float radarRcsRearFactor;
    descriptor: F
  public float radarRcsTimeFactor;
    descriptor: F
  public int radarContactHoldTick;
    descriptor: I
  public java.lang.String radarElevationReference;
    descriptor: Ljava/lang/String;
  public java.lang.String radarElevationCoverage;
    descriptor: Ljava/lang/String;
  public boolean enableBVR;
    descriptor: Z
  public float radarMinScanAltitude;
    descriptor: F
  public float radarMaxScanAltitude;
    descriptor: F
  public java.lang.String radarSearchType;
    descriptor: Ljava/lang/String;
  public float radarTrackAzimuthDeg;
    descriptor: F
  public float radarTrackElevationDeg;
    descriptor: F
  public int radarRetargetCooldownTick;
    descriptor: I
  public java.lang.String nameOnRWR;
    descriptor: Ljava/lang/String;
  public boolean enableECMJammer;
    descriptor: Z
  public int ecmJammerWaitTime;
    descriptor: I
  public int ecmJammerUseTime;
    descriptor: I
  public int ecmJammerType;
    descriptor: I
  public int hudType;
    descriptor: I
  public int weaponGroupType;
    descriptor: I
  public float armorExplosionDamageMultiplier;
    descriptor: F
  public boolean hasPhotoelectricJammer;
    descriptor: Z
  public boolean hasDIRCM;
    descriptor: Z
  public final java.util.List<java.lang.Float> impactAngleThresholds;
    descriptor: Ljava/util/List;
  public final java.util.List<java.lang.Float> impactAngleCoefficients;
    descriptor: Ljava/util/List;
  public float impactRicochetStartAngle;
    descriptor: F
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$SignMarker> signMarkers;
    descriptor: Ljava/util/List;
  public float oneProbeScale;
    descriptor: F
  public boolean fuelSupplyInfinite;
    descriptor: Z
  public boolean electric;
    descriptor: Z
  public boolean allowBattery;
    descriptor: Z
  protected java.util.Map<java.lang.String, java.lang.Float> fluidType;
    descriptor: Ljava/util/Map;
  private java.lang.String lastWeaponType;
    descriptor: Ljava/lang/String;
  private int lastWeaponIndex;
    descriptor: I
  private com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon lastWeaponPart;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;
  private java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> hudCache;
    descriptor: Ljava/util/List;
  public float getPayloadMassLimit();
    descriptor: ()F

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo(com.norwood.mcheli.helper.addon.AddonResourceLocation, java.lang.String, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/helper/addon/AddonResourceLocation;Ljava/lang/String;Ljava/lang/String;)V

  public static java.lang.String[] getCannotReloadItem();
    descriptor: ()[Ljava/lang/String;

  public boolean isFuelValid(net.minecraftforge.fluids.FluidStack);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;)Z

  public float getFuelConsumption(java.lang.String);
    descriptor: (Ljava/lang/String;)F

  public java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> getHudCache();
    descriptor: ()Ljava/util/List;

  private java.util.List<com.norwood.mcheli.hud.direct_drawable.DirectDrawable> buildHudCache();
    descriptor: ()Ljava/util/List;

  public net.minecraft.item.ItemStack getItemStack();
    descriptor: ()Lnet/minecraft/item/ItemStack;

  public abstract java.lang.String getDirectoryName();
    descriptor: ()Ljava/lang/String;

  public abstract java.lang.String getKindName();
    descriptor: ()Ljava/lang/String;

  public float getDefaultSoundRange();
    descriptor: ()F

  public java.util.List<com.norwood.mcheli.aircraft.MCH_AircraftInfo$Wheel> getDefaultWheelList();
    descriptor: ()Ljava/util/List;

  public float getDefaultRotorSpeed();
    descriptor: ()F

  private float getDefaultStepHeight();
    descriptor: ()F

  public boolean haveRepellingHook();
    descriptor: ()Z

  public boolean haveFlare();
    descriptor: ()Z

  public boolean haveAPS();
    descriptor: ()Z

  public boolean haveMaintenance();
    descriptor: ()Z

  public boolean haveECMJammer();
    descriptor: ()Z

  public boolean haveCanopy();
    descriptor: ()Z

  public boolean haveLandingGear();
    descriptor: ()Z

  public abstract java.lang.String getDefaultHudName(int);
    descriptor: (I)Ljava/lang/String;

  public boolean validate() throws java.lang.Exception;
    descriptor: ()Z

  private void ensureImpactDamageDefaults();
    descriptor: ()V

  public float getImpactDamageCoefficient(float);
    descriptor: (F)F

  public boolean shouldRicochetByImpactAngle(float);
    descriptor: (F)Z

  public int getInfo_MaxSeatNum();
    descriptor: ()I

  public int getNumSeatAndRack();
    descriptor: ()I

  public int getNumSeat();
    descriptor: ()I

  public int getNumRack();
    descriptor: ()I

  public int getNumHud();
    descriptor: ()I

  public float getMaxSpeed();
    descriptor: ()F

  public float getMinRotationPitch();
    descriptor: ()F

  public float getMaxRotationPitch();
    descriptor: ()F

  public float getMinRotationRoll();
    descriptor: ()F

  public float getMaxRotationRoll();
    descriptor: ()F

  public int getDefaultMaxZoom();
    descriptor: ()I

  public boolean haveHatch();
    descriptor: ()Z

  public boolean havePartCamera();
    descriptor: ()Z

  public boolean havePartThrottle();
    descriptor: ()Z

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet getWeaponSetById(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$WeaponSet;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getWeaponById(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public int getWeaponIdByName(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getWeaponByName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public void addTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$WeaponSet getOrCreateWeaponSet(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$WeaponSet;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon getLastWeaponPart();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;

  public void setLastWeaponPart(com.norwood.mcheli.aircraft.MCH_AircraftInfo$PartWeapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$PartWeapon;)V

  public int getWeaponCount();
    descriptor: ()I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$CrawlerTrack createCrawlerTrack(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$CrawlerTrack;

  public java.lang.String getTextureName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getNextTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  public boolean canReloadItem(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public boolean haveChaff();
    descriptor: ()Z

  public java.lang.String toString();
    descriptor: ()Ljava/lang/String;

  public void onPostReload();
    descriptor: ()V

  public void setFluidType(java.util.Map<java.lang.String, java.lang.Float>);
    descriptor: (Ljava/util/Map;)V

  public java.util.Map<java.lang.String, java.lang.Float> getFluidType();
    descriptor: ()Ljava/util/Map;

  private static java.lang.String jvmdowngrader$concat$toString$1(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, int, java.lang.String, boolean, java.lang.String, boolean, boolean, boolean, int, boolean, boolean, boolean, boolean, boolean, float, float, boolean, float, float, float, int, float, float, float, boolean, int, boolean, boolean, boolean, boolean, float, float, boolean, boolean, java.lang.String, float, float, boolean, int, float, float, float, float, int, float, boolean, float, float, float, float, float, int, int, float, boolean, float, float, float, float, float, java.lang.String, boolean, java.lang.String, float, float, float, float);
    descriptor: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;ZLjava/lang/String;ZZZIZZZZZFFZFFFIFFFZIZZZZFFZZLjava/lang/String;FFZIFFFFIFZFFFFFIIFZFFFFFLjava/lang/String;ZLjava/lang/String;FFFF)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$toString$1(float, float, boolean, float, float, float, float, float, float, float, float, float, float, float, boolean, float, float, int, float, boolean, boolean, java.lang.String, float, float, float, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, float, float, int, int, int, int, int, int, int, int, float, java.lang.String, int, java.lang.String);
    descriptor: (FFZFFFFFFFFFFFZFFIFZZLjava/lang/String;FFFLjava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;FFIIIIIIIIFLjava/lang/String;ILjava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$toString$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "MCH_EntityAircraft.java"
public abstract class com.norwood.mcheli.aircraft.MCH_EntityAircraft extends com.norwood.mcheli.wrapper.W_EntityContainer implements com.cleanroommc.modularui.api.IGuiHolder<com.norwood.mcheli.factories.AircraftGuiData>, com.norwood.mcheli.weapon.MCH_IEntityLockChecker, com.norwood.mcheli.aircraft.MCH_IEntityCanRideAircraft, net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData, com.norwood.mcheli.helper.entity.IEntitySinglePassenger, com.norwood.mcheli.helper.entity.ITargetMarkerObject, net.minecraftforge.fluids.capability.IFluidHandler, com.norwood.mcheli.uav.IPairableUav {
  public static final int CMN_ID_GUNNER_STATUS;
    descriptor: I
  public static final int CMN_ID_RADAR_ENABLED;
    descriptor: I
  public static final int CMN_ID_MORTAR_RADAR_ENABLED;
    descriptor: I
  public static final int CMN_ID_ECM_JAMMER_ENABLED;
    descriptor: I
  protected static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> PART_STAT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> DAMAGE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> UAV_STATION;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> STATUS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> USE_WEAPON;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> FUEL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> ROT_ROLL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> THROTTLE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> ID_TYPE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> TEXTURE_NAME;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> FUEL_FF;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> COMMAND;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> HARDPOINT_PAYLOAD_STATE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Float> HARDPOINT_PAYLOAD_MASS;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> HARDPOINT_PAYLOAD_REVISION;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> UNMAPPED_PAYLOAD_COUNT;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> ERA_STATE;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final com.norwood.mcheli.aircraft.MCH_EntitySeat[] seatsDummy;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;
  private static final int EXTRA_BOUNDING_BOX_CACHE_TICKS;
    descriptor: I
  public final com.norwood.mcheli.MCH_LowPassFilterFloat lowPassPartialTicks;
    descriptor: Lcom/norwood/mcheli/MCH_LowPassFilterFloat;
  public final com.norwood.mcheli.aircraft.MCH_MissileDetector missileDetector;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_MissileDetector;
  public final com.norwood.mcheli.MCH_Camera camera;
    descriptor: Lcom/norwood/mcheli/MCH_Camera;
  public final java.util.HashMap<net.minecraft.entity.Entity, java.lang.Integer> noCollisionEntities;
    descriptor: Ljava/util/HashMap;
  public final java.util.List<com.norwood.mcheli.aircraft.MCH_EntityAircraft$UnmountReserve> listUnmountReserve;
    descriptor: Ljava/util/List;
  protected final com.norwood.mcheli.weapon.MCH_WeaponSet dummyWeapon;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponSet;
  protected final com.norwood.mcheli.aircraft.MCH_SoundUpdater soundUpdater;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_SoundUpdater;
  private final com.norwood.mcheli.MCH_Queue<net.minecraft.util.math.Vec3d> prevPosition;
    descriptor: Lcom/norwood/mcheli/MCH_Queue;
  private final com.norwood.mcheli.flare.MCH_Flare flareDv;
    descriptor: Lcom/norwood/mcheli/flare/MCH_Flare;
  private final com.norwood.mcheli.flare.MCH_APS apsDv;
    descriptor: Lcom/norwood/mcheli/flare/MCH_APS;
  private final com.norwood.mcheli.aircraft.MCH_Radar entityRadar;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Radar;
  private final com.norwood.mcheli.aircraft.MCH_EntityHitBox pilotSeat;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_EntityHitBox;
  private final com.norwood.mcheli.aircraft.MCH_AircraftInventory inventory;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;
  public boolean isRequestedSyncStatus;
    descriptor: Z
  public double currentSpeed;
    descriptor: D
  public float rotationRoll;
    descriptor: F
  public float prevRotationRoll;
    descriptor: F
  public org.joml.Quaternionf orientation;
    descriptor: Lorg/joml/Quaternionf;
  public org.joml.Quaternionf freeLookOffset;
    descriptor: Lorg/joml/Quaternionf;
  public boolean aircraftRollRev;
    descriptor: Z
  public boolean aircraftRotChanged;
    descriptor: Z
  public float throttleBack;
    descriptor: F
  public double beforeHoverThrottle;
    descriptor: D
  public boolean throttleUp;
    descriptor: Z
  public boolean throttleDown;
    descriptor: Z
  public boolean moveLeft;
    descriptor: Z
  public boolean moveRight;
    descriptor: Z
  public float[] rotCrawlerTrack;
    descriptor: [F
  public float[] prevRotCrawlerTrack;
    descriptor: [F
  public float[] throttleCrawlerTrack;
    descriptor: [F
  public float[] rotTrackRoller;
    descriptor: [F
  public float[] prevRotTrackRoller;
    descriptor: [F
  public float rotWheel;
    descriptor: F
  public float prevRotWheel;
    descriptor: F
  public float rotYawWheel;
    descriptor: F
  public float prevRotYawWheel;
    descriptor: F
  public com.norwood.mcheli.flare.MCH_Chaff chaff;
    descriptor: Lcom/norwood/mcheli/flare/MCH_Chaff;
  public int chaffUseTime;
    descriptor: I
  public int recoilCount;
    descriptor: I
  public float recoilYaw;
    descriptor: F
  public float recoilValue;
    descriptor: F
  public int ironCurtainRunningTick;
    descriptor: I
  public float ironCurtainLastFactor;
    descriptor: F
  public float ironCurtainCurrentFactor;
    descriptor: F
  public int ironCurtainWaveTimer;
    descriptor: I
  public int brightness;
    descriptor: I
  public int waitMountEntity;
    descriptor: I
  public boolean keepOnRideRotation;
    descriptor: Z
  public float lastRiderYaw;
    descriptor: F
  public float prevLastRiderYaw;
    descriptor: F
  public float lastRiderPitch;
    descriptor: F
  public float prevLastRiderPitch;
    descriptor: F
  public int repairCount;
    descriptor: I
  public int beforeDamageTaken;
    descriptor: I
  public int timeSinceHit;
    descriptor: I
  public int serverNoMoveCount;
    descriptor: I
  public net.minecraft.entity.Entity lastAttackedEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public float rotDestroyedYaw;
    descriptor: F
  public float rotDestroyedPitch;
    descriptor: F
  public float rotDestroyedRoll;
    descriptor: F
  public int damageSinceDestroyed;
    descriptor: I
  public boolean isFirstDamageSmoke;
    descriptor: Z
  public net.minecraft.util.math.Vec3d[] prevDamageSmokePos;
    descriptor: [Lnet/minecraft/util/math/Vec3d;
  public com.norwood.mcheli.aircraft.MCH_Parts partHatch;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_Parts partCanopy;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_Parts partLandingGear;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_Parts;
  public com.norwood.mcheli.aircraft.MCH_EntityAircraft$WeaponBay[] weaponBays;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft$WeaponBay;
  public float[] rotPartRotation;
    descriptor: [F
  public float[] prevRotPartRotation;
    descriptor: [F
  public float lastSearchLightYaw;
    descriptor: F
  public float lastSearchLightPitch;
    descriptor: F
  public float rotLightHatch;
    descriptor: F
  public float prevRotLightHatch;
    descriptor: F
  public com.norwood.mcheli.aircraft.MCH_BoundingBox[] extraBoundingBox;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;
  public java.lang.String lastBBName;
    descriptor: Ljava/lang/String;
  public float lastBBDamageFactor;
    descriptor: F
  public com.norwood.mcheli.aircraft.MCH_BoundingBox lastBBHit;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;
  public float ropesLength;
    descriptor: F
  public double prevLandInDistance;
    descriptor: D
  public net.minecraft.util.math.Vec3d impactPos;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public net.minecraft.util.math.Vec3d prevImpactPos;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  public float thirdPersonDist;
    descriptor: F
  public boolean cs_dismountAll;
    descriptor: Z
  public boolean cs_heliAutoThrottleDown;
    descriptor: Z
  public boolean cs_planeAutoThrottleDown;
    descriptor: Z
  public boolean cs_tankAutoThrottleDown;
    descriptor: Z
  public boolean canRideRackStatus;
    descriptor: Z
  public int ecmJammerRunningTick;
    descriptor: I
  public int ecmJammerWaitTick;
    descriptor: I
  public int jammingTick;
    descriptor: I
  protected double velocityX;
    descriptor: D
  protected double velocityY;
    descriptor: D
  protected double velocityZ;
    descriptor: D
  protected double aircraftX;
    descriptor: D
  protected double aircraftY;
    descriptor: D
  protected double aircraftZ;
    descriptor: D
  protected double aircraftYaw;
    descriptor: D
  protected double aircraftPitch;
    descriptor: D
  protected int aircraftPosRotInc;
    descriptor: I
  protected com.norwood.mcheli.weapon.MCH_WeaponSet[] weapons;
    descriptor: [Lcom/norwood/mcheli/weapon/MCH_WeaponSet;
  protected int[] currentWeaponID;
    descriptor: [I
  protected int useWeaponStat;
    descriptor: I
  protected net.minecraft.entity.Entity lastRiddenByEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  protected net.minecraft.entity.Entity lastRidingEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  protected boolean isGunnerMode;
    descriptor: Z
  protected boolean isGunnerModeOtherSeat;
    descriptor: Z
  protected boolean isGunnerFreeLookMode;
    descriptor: Z
  protected int hitStatus;
    descriptor: I
  private int commonStatus;
    descriptor: I
  private double currentThrottle;
    descriptor: D
  private double prevCurrentThrottle;
    descriptor: D
  private int currentFlareIndex;
    descriptor: I
  private com.norwood.mcheli.weapon.MCH_EntityTvMissile TVmissile;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;
  private int radarRotate;
    descriptor: I
  private int cameraId;
    descriptor: I
  private com.norwood.mcheli.aircraft.MCH_EntitySeat[] seats;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;
  private com.norwood.mcheli.aircraft.MCH_SeatInfo[] seatsInfo;
    descriptor: [Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;
  private boolean switchSeat;
    descriptor: Z
  private int seatSearchCount;
    descriptor: I
  private boolean detachedWeaponAimActive;
    descriptor: Z
  private float detachedWeaponAimYaw;
    descriptor: F
  private float prevDetachedWeaponAimYaw;
    descriptor: F
  private float detachedWeaponAimPitch;
    descriptor: F
  private float prevDetachedWeaponAimPitch;
    descriptor: F
  private boolean packetWeaponUserAimActive;
    descriptor: Z
  private net.minecraft.entity.Entity packetWeaponUserAimUser;
    descriptor: Lnet/minecraft/entity/Entity;
  private float packetWeaponUserYaw;
    descriptor: F
  private float packetWeaponUserPitch;
    descriptor: F
  private net.minecraft.entity.Entity[] partEntities;
    descriptor: [Lnet/minecraft/entity/Entity;
  private net.minecraft.util.math.AxisAlignedBB[] cachedExtraCollisionBoxes;
    descriptor: [Lnet/minecraft/util/math/AxisAlignedBB;
  private net.minecraft.util.math.AxisAlignedBB cachedExtraCollisionSweepBox;
    descriptor: Lnet/minecraft/util/math/AxisAlignedBB;
  private int extraBoundingBoxStationaryTicks;
    descriptor: I
  private boolean sampledExtraBoundingBoxTransform;
    descriptor: Z
  private double lastExtraBoundingBoxPosX;
    descriptor: D
  private double lastExtraBoundingBoxPosY;
    descriptor: D
  private double lastExtraBoundingBoxPosZ;
    descriptor: D
  private float lastExtraBoundingBoxYaw;
    descriptor: F
  private float lastExtraBoundingBoxPitch;
    descriptor: F
  private float lastExtraBoundingBoxRoll;
    descriptor: F
  private java.lang.String eraStateForSync;
    descriptor: Ljava/lang/String;
  private net.minecraft.nbt.NBTTagList hardpointPayloads;
    descriptor: Lnet/minecraft/nbt/NBTTagList;
  private net.minecraft.entity.Entity payloadOperator;
    descriptor: Lnet/minecraft/entity/Entity;
  private int selectedPayloadSlot;
    descriptor: I
  private java.lang.String cachedClientPayloadState;
    descriptor: Ljava/lang/String;
  private net.minecraft.nbt.NBTTagList cachedClientPayloads;
    descriptor: Lnet/minecraft/nbt/NBTTagList;
  private com.norwood.mcheli.uav.IUavStation uavStation;
    descriptor: Lcom/norwood/mcheli/uav/IUavStation;
  private java.util.UUID pairedStationId;
    descriptor: Ljava/util/UUID;
  private com.norwood.mcheli.chain.MCH_EntityChain towChainEntity;
    descriptor: Lcom/norwood/mcheli/chain/MCH_EntityChain;
  private com.norwood.mcheli.chain.MCH_EntityChain towedChainEntity;
    descriptor: Lcom/norwood/mcheli/chain/MCH_EntityChain;
  private int tickRepelling;
    descriptor: I
  private int lastUsedRopeIndex;
    descriptor: I
  private boolean isParachuting;
    descriptor: Z
  private boolean isHoveringMode;
    descriptor: Z
  private double fuelConsumption;
    descriptor: D
  private int fuelSuppliedCount;
    descriptor: I
  private int supplyAmmoWait;
    descriptor: I
  private boolean beforeSupplyAmmo;
    descriptor: Z
  private double lastLandInDistance;
    descriptor: D
  private double lastCalcLandInDistanceCount;
    descriptor: D
  private com.norwood.mcheli.aircraft.MCH_AircraftInfo acInfo;
    descriptor: Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;
  private java.lang.String commonUniqueId;
    descriptor: Ljava/lang/String;
  private int modeSwitchCooldown;
    descriptor: I
  private int despawnCount;
    descriptor: I
  private int countOnUpdate;
    descriptor: I
  private boolean dismountedUserCtrl;
    descriptor: Z
  private int lastCalcPredictedImpactPointCount;
    descriptor: I
  private net.minecraft.util.math.Vec3d lastPredictedImpactPoint;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  static final boolean $assertionsDisabled;
    descriptor: Z
  public com.norwood.mcheli.aircraft.MCH_EntityAircraft(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public static com.norwood.mcheli.aircraft.MCH_EntityAircraft getAircraft_RiddenOrControl(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;

  private static void getCollisionBoxes(net.minecraft.entity.Entity, net.minecraft.util.math.AxisAlignedBB, java.util.List<net.minecraft.util.math.AxisAlignedBB>);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;)V

  public static java.util.List<net.minecraft.util.math.AxisAlignedBB> getCollisionBoxes(net.minecraft.entity.Entity, net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;

  public static float abs(float);
    descriptor: (F)F

  public static double abs(double);
    descriptor: (D)D

  private static boolean hasIndependentMountedAim(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  private static float stepWrappedAngle(float, float, float);
    descriptor: (FFF)F

  private static float stepLinearAngle(float, float, float);
    descriptor: (FFF)F

  private static boolean hasWeaponYawControl(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  private static boolean hasExplicitWeaponPitchLimit(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)Z

  public boolean func_70112_a(double);
    descriptor: (D)Z

  protected void func_70088_a();
    descriptor: ()V

  public float getServerRoll();
    descriptor: ()F

  public float getYaw();
    descriptor: ()F

  public void setRotYaw(float);
    descriptor: (F)V

  public float getPitch();
    descriptor: ()F

  public void setRotPitch(float);
    descriptor: (F)V

  public float getRoll();
    descriptor: ()F

  public void setRotRoll(float);
    descriptor: (F)V

  public void applyOnGroundPitch(float);
    descriptor: (F)V

  public float calcRotYaw(float);
    descriptor: (F)F

  public float calcRotPitch(float);
    descriptor: (F)F

  public float calcRotRoll(float);
    descriptor: (F)F

  protected void func_70101_b(float, float);
    descriptor: (FF)V

  public boolean isInfinityAmmo(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isInfinityFuel(net.minecraft.entity.Entity, boolean);
    descriptor: (Lnet/minecraft/entity/Entity;Z)Z

  public void setCommand(java.lang.String, net.minecraft.entity.player.EntityPlayer);
    descriptor: (Ljava/lang/String;Lnet/minecraft/entity/player/EntityPlayer;)V

  public void setCommandForce(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public java.lang.String getCommand();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getKindName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getEntityType();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getTypeName();
    descriptor: ()Ljava/lang/String;

  public void setTypeName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public abstract void changeType(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public boolean isTargetDrone();
    descriptor: ()Z

  public boolean isUAV();
    descriptor: ()Z

  public boolean isNewUAV();
    descriptor: ()Z

  public boolean isAlwaysCameraView();
    descriptor: ()Z

  public float getStealth();
    descriptor: ()F

  public com.norwood.mcheli.aircraft.MCH_AircraftInventory getGuiInventory();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;

  public double getCurrentThrottle();
    descriptor: ()D

  public void setCurrentThrottle(double);
    descriptor: (D)V

  public java.lang.String getCommonUniqueId();
    descriptor: ()Ljava/lang/String;

  public void setCommonUniqueId(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setTowChainEntity(com.norwood.mcheli.chain.MCH_EntityChain);
    descriptor: (Lcom/norwood/mcheli/chain/MCH_EntityChain;)V

  public int getDespawnCount();
    descriptor: ()I

  public void setDespawnCount(int);
    descriptor: (I)V

  public int getCountOnUpdate();
    descriptor: ()I

  public void openGui(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void openContainer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public com.norwood.mcheli.uav.IUavStation getUavStation();
    descriptor: ()Lcom/norwood/mcheli/uav/IUavStation;

  public void setUavStation(com.norwood.mcheli.uav.IUavStation);
    descriptor: (Lcom/norwood/mcheli/uav/IUavStation;)V

  public java.util.UUID getPairedStation();
    descriptor: ()Ljava/util/UUID;

  public void setPairedStation(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public boolean isCreative(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public net.minecraft.entity.Entity getRiddenByEntity();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public boolean getCommonStatus(int);
    descriptor: (I)Z

  public void setCommonStatus(int, boolean);
    descriptor: (IZ)V

  public void setCommonStatus(int, boolean, boolean);
    descriptor: (IZZ)V

  public double getThrottle();
    descriptor: ()D

  public void setThrottle(double);
    descriptor: (D)V

  public int getMaxHP();
    descriptor: ()I

  public int getHP();
    descriptor: ()I

  public int getDamageTaken();
    descriptor: ()I

  public void setDamageTaken(int);
    descriptor: (I)V

  public void destroyAircraft();
    descriptor: ()V

  public boolean isDestroyed();
    descriptor: ()Z

  public boolean isEntityRadarMounted();
    descriptor: ()Z

  public boolean canFloatWater();
    descriptor: ()Z

  public int func_70070_b();
    descriptor: ()I

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$CameraPosition getCameraPosInfo();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$CameraPosition;

  public void setCameraId(int);
    descriptor: (I)V

  public boolean canSwitchCameraPos();
    descriptor: ()Z

  public int getCameraPosNum();
    descriptor: ()I

  public void onAcInfoReloaded();
    descriptor: ()V

  public void writeSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  public void readSpawnData(io.netty.buffer.ByteBuf);
    descriptor: (Lio/netty/buffer/ByteBuf;)V

  protected void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  protected void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String);
    descriptor: (ILjava/lang/String;Ljava/lang/String;)Z

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String, net.minecraft.item.ItemStack);
    descriptor: (ILjava/lang/String;Ljava/lang/String;Lnet/minecraft/item/ItemStack;)Z

  public boolean addHardpointPayload(int, java.lang.String, java.lang.String, net.minecraft.item.ItemStack, float);
    descriptor: (ILjava/lang/String;Ljava/lang/String;Lnet/minecraft/item/ItemStack;F)Z

  public boolean removeHardpointPayload(int);
    descriptor: (I)Z

  public int getHardpointSlot(com.norwood.mcheli.weapon.MCH_WeaponSet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;I)I

  public net.minecraft.nbt.NBTTagList getHardpointPayloads();
    descriptor: ()Lnet/minecraft/nbt/NBTTagList;

  public net.minecraft.nbt.NBTTagCompound getHardpointPayload(int);
    descriptor: (I)Lnet/minecraft/nbt/NBTTagCompound;

  private net.minecraft.nbt.NBTTagList payloadsForCurrentSide();
    descriptor: ()Lnet/minecraft/nbt/NBTTagList;

  private void syncHardpointPayloadState();
    descriptor: ()V

  public int getPayloadLoadoutRevision();
    descriptor: ()I

  public int getUnmappedPayloadCount();
    descriptor: ()I

  public boolean recoverUnmappedPayload(java.util.function.Predicate<net.minecraft.nbt.NBTTagCompound>);
    descriptor: (Ljava/util/function/Predicate;)Z

  public void selectPayloadStation(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public float getExternalPayloadMass();
    descriptor: ()F

  protected float getPayloadHandlingFactor();
    descriptor: ()F

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  private boolean shouldIgnoreDamage(net.minecraft.util.DamageSource);
    descriptor: (Lnet/minecraft/util/DamageSource;)Z

  private float calculateDamage(net.minecraft.util.DamageSource, float, float);
    descriptor: (Lnet/minecraft/util/DamageSource;FF)F

  private boolean evaluatePlayerAttack(net.minecraft.entity.player.EntityPlayer, java.lang.String, float);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Ljava/lang/String;F)Z

  private void applyDamage(net.minecraft.util.DamageSource, float, java.lang.String, float);
    descriptor: (Lnet/minecraft/util/DamageSource;FLjava/lang/String;F)V

  private void handleDestruction(net.minecraft.util.DamageSource, net.minecraft.entity.Entity, java.lang.String, boolean);
    descriptor: (Lnet/minecraft/util/DamageSource;Lnet/minecraft/entity/Entity;Ljava/lang/String;Z)V

  private void dropItemIfNeeded(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  private void playDamageSound();
    descriptor: ()V

  public boolean isExploded();
    descriptor: ()Z

  public void destruct();
    descriptor: ()V

  public net.minecraft.entity.item.EntityItem func_70099_a(net.minecraft.item.ItemStack, float);
    descriptor: (Lnet/minecraft/item/ItemStack;F)Lnet/minecraft/entity/item/EntityItem;

  public void setAcDataToItem(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public void getAcDataFromItem(net.minecraft.item.ItemStack);
    descriptor: (Lnet/minecraft/item/ItemStack;)V

  public boolean func_70300_a(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void func_70108_f(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void func_70024_g(double, double, double);
    descriptor: (DDD)V

  public void func_70016_h(double, double, double);
    descriptor: (DDD)V

  public void onFirstUpdate();
    descriptor: ()V

  public void onRidePilotFirstUpdate();
    descriptor: ()V

  public void addCurrentThrottle(double);
    descriptor: (D)V

  public boolean canMouseRot();
    descriptor: ()Z

  public boolean canUpdateYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canUpdatePitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canUpdateRoll(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isOverridePlayerYaw();
    descriptor: ()Z

  public boolean isOverridePlayerPitch();
    descriptor: ()Z

  public double getAddRotationYawLimit();
    descriptor: ()D

  public double getAddRotationPitchLimit();
    descriptor: ()D

  public double getAddRotationRollLimit();
    descriptor: ()D

  public float getYawFactor();
    descriptor: ()F

  public float getPitchFactor();
    descriptor: ()F

  public float getRollFactor();
    descriptor: ()F

  public abstract void onUpdateAngles(float);
    descriptor: (F)V

  public float getControlRotYaw(float, float, float);
    descriptor: (FFF)F

  public float getControlRotPitch(float, float, float);
    descriptor: (FFF)F

  public float getControlRotRoll(float, float, float);
    descriptor: (FFF)F

  public void setAngles(net.minecraft.entity.Entity, boolean, float, float, float, float, float, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;ZFFFFFFF)V

  private void applyQuatAngles(float, float, float, float);
    descriptor: (FFFF)V

  public void resyncOrientationFromEuler();
    descriptor: ()V

  public boolean canSwitchSearchLight(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isSearchLightON();
    descriptor: ()Z

  public void setSearchLight(boolean);
    descriptor: (Z)V

  public boolean isRadarEnabledRuntime();
    descriptor: ()Z

  public void setRadarEnabledRuntime(boolean);
    descriptor: (Z)V

  public void setRadarEnabledRuntime(boolean, boolean);
    descriptor: (ZZ)V

  public boolean isECMJammerUsing();
    descriptor: ()Z

  public void setECMJammerUsing(boolean);
    descriptor: (Z)V

  public boolean useECMJammer();
    descriptor: ()Z

  public void setMortarRadarEnabledRuntime(boolean);
    descriptor: (Z)V

  public boolean haveSearchLight();
    descriptor: ()Z

  public float getSearchLightValue(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public abstract void onUpdateAircraft();
    descriptor: ()V

  public void func_70071_h_();
    descriptor: ()V

  private void updateNoCollisionEntities();
    descriptor: ()V

  public void updateControl();
    descriptor: ()V

  public void updateRecoil(float);
    descriptor: (F)V

  private void updatePartLightHatch();
    descriptor: ()V

  public void updateExtraBoundingBox();
    descriptor: ()V

  private void carryPlayersOnExtraBoundingBoxes();
    descriptor: ()V

  private boolean isPlayerStandingOnExtraCollisionBox(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/AxisAlignedBB;)Z

  private net.minecraft.util.math.Vec3d getExtraBoundingBoxCarryDelta(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.aircraft.MCH_BoundingBox);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;)Lnet/minecraft/util/math/Vec3d;

  private boolean movePlayerByPlatformDelta(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/Vec3d;)Z

  private boolean hasMountedEntities();
    descriptor: ()Z

  private boolean hasExtraBoundingBoxTransformChanged();
    descriptor: ()Z

  private void updateExtraBoundingBoxStationaryState(boolean);
    descriptor: (Z)V

  private boolean hasPlayersInsideCachedExtraCollisionBoxes();
    descriptor: ()Z

  private void cacheExtraBoundingBoxPhysicsState(net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/util/math/AxisAlignedBB;)V

  private void invalidateExtraBoundingBoxPhysicsCache();
    descriptor: ()V

  public net.minecraft.util.math.AxisAlignedBB[] getExtraCollisionBoxesForPhysics();
    descriptor: ()[Lnet/minecraft/util/math/AxisAlignedBB;

  public void updatePartWheel();
    descriptor: ()V

  public void updatePartCrawlerTrack();
    descriptor: ()V

  public void checkServerNoMove();
    descriptor: ()V

  public boolean haveRotPart();
    descriptor: ()Z

  public void onUpdate_PartRotation();
    descriptor: ()V

  public void onRideEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getAlt(double, double, double);
    descriptor: (DDD)I

  public boolean canRepell();
    descriptor: ()Z

  private void onUpdate_Repelling();
    descriptor: ()V

  private void onUpdate_UnmountCrewRepelling();
    descriptor: ()V

  public void unmountEntityRepelling(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, int);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;I)V

  private void onUpdate_UnmountCrew();
    descriptor: ()V

  public void unmountAircraft();
    descriptor: ()V

  public boolean canUnmount(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void unmount(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public boolean canParachute(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void onUpdate_RidingEntity();
    descriptor: ()V

  public void explosionByCrash(double);
    descriptor: (D)V

  public void onUpdate_CollisionGroundDamage();
    descriptor: ()V

  public float getGiveDamageRot();
    descriptor: ()F

  public void applyServerPositionAndRotation();
    descriptor: ()V

  protected void autoRepair();
    descriptor: ()V

  public boolean repair(int);
    descriptor: (I)Z

  public void repairOtherAircraft();
    descriptor: ()V

  protected void regenerationMob();
    descriptor: ()V

  public double getWaterDepth();
    descriptor: ()D

  public boolean canSupply();
    descriptor: ()Z

  public int getFuel();
    descriptor: ()I

  public void setFuel(int);
    descriptor: (I)V

  public net.minecraftforge.fluids.FluidStack getFuelStack();
    descriptor: ()Lnet/minecraftforge/fluids/FluidStack;

  public net.minecraftforge.fluids.Fluid getFuelFluid();
    descriptor: ()Lnet/minecraftforge/fluids/Fluid;

  public java.lang.String getFuelType();
    descriptor: ()Ljava/lang/String;

  public void setFuelType(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void setFuelType(net.minecraftforge.fluids.Fluid);
    descriptor: (Lnet/minecraftforge/fluids/Fluid;)V

  public float getFuelPercentage();
    descriptor: ()F

  public boolean canUseFuel(boolean);
    descriptor: (Z)Z

  public boolean canUseFuel();
    descriptor: ()Z

  public int getMaxFuel();
    descriptor: ()I

  public boolean isElectric();
    descriptor: ()Z

  public boolean allowBattery();
    descriptor: ()Z

  public int addEnergy(int, boolean);
    descriptor: (IZ)I

  public int extractEnergy(int, boolean);
    descriptor: (IZ)I

  public void supplyFuel();
    descriptor: ()V

  public boolean canAcceptFuel(net.minecraftforge.fluids.Fluid);
    descriptor: (Lnet/minecraftforge/fluids/Fluid;)Z

  public void updateFuel();
    descriptor: ()V

  private void handleItemFuelRefuel(com.norwood.mcheli.aircraft.MCH_AircraftInventory, net.minecraft.item.ItemStack, int, int);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;Lnet/minecraft/item/ItemStack;II)V

  private void triggerRefuelCriteria();
    descriptor: ()V

  private boolean manageOutputSlot(com.norwood.mcheli.aircraft.MCH_AircraftInventory, net.minecraft.item.ItemStack, net.minecraft.item.ItemStack);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInventory;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z

  private void updateElectricBattery();
    descriptor: ()V

  public void dumpFuel();
    descriptor: ()V

  public float getFuelConsumptionFactor();
    descriptor: ()F

  public void updateSupplyAmmo();
    descriptor: ()V

  public void supplyAmmo(int);
    descriptor: (I)V

  public void supplyAmmo(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)V

  public void supplyAmmoToOtherAircraft();
    descriptor: ()V

  public boolean canPlayerSupplyAmmo(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)Z

  public boolean canPlayerSupplyAmmo(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  public java.util.List<net.minecraft.item.ItemStack> getMissingAmmo(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Ljava/util/List;

  public java.lang.String getTextureName();
    descriptor: ()Ljava/lang/String;

  public void setTextureName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public void switchNextTextureName();
    descriptor: ()V

  public void zoomCamera();
    descriptor: ()V

  public int getZoomMax();
    descriptor: ()I

  public boolean canZoom();
    descriptor: ()Z

  public boolean canSwitchCameraMode();
    descriptor: ()Z

  public boolean canSwitchCameraMode(int);
    descriptor: (I)Z

  public int getCameraMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)I

  public void switchCameraMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void switchCameraMode(net.minecraft.entity.player.EntityPlayer, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;I)V

  public void updateCameraViewers();
    descriptor: ()V

  public void updateRadar(int);
    descriptor: (I)V

  public void initRadar();
    descriptor: ()V

  public java.util.ArrayList<com.norwood.mcheli.MCH_Vector2> getRadarEntityList();
    descriptor: ()Ljava/util/ArrayList;

  public java.util.ArrayList<com.norwood.mcheli.MCH_Vector2> getRadarEnemyList();
    descriptor: ()Ljava/util/ArrayList;

  public void func_70091_d(net.minecraft.entity.MoverType, double, double, double);
    descriptor: (Lnet/minecraft/entity/MoverType;DDD)V

  protected void onUpdate_updateBlock();
    descriptor: ()V

  public void onUpdate_ParticleSmoke();
    descriptor: ()V

  protected void onUpdate_ParticleSandCloud(boolean);
    descriptor: (Z)V

  protected boolean func_70041_e_();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB func_70114_g(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/AxisAlignedBB;

  public net.minecraft.util.math.AxisAlignedBB func_70046_E();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  public double func_70042_X();
    descriptor: ()D

  public float getShadowSize();
    descriptor: ()F

  public boolean func_70067_L();
    descriptor: ()Z

  public boolean useFlare(int);
    descriptor: (I)Z

  public int getCurrentFlareType();
    descriptor: ()I

  public void nextFlareType();
    descriptor: ()V

  public boolean canUseFlare();
    descriptor: ()Z

  public boolean isFlarePreparation();
    descriptor: ()Z

  public boolean isFlareUsing();
    descriptor: ()Z

  public int getFlareTick();
    descriptor: ()I

  public boolean haveFlare();
    descriptor: ()Z

  public com.norwood.mcheli.aircraft.MCH_EntitySeat[] getSeats();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public int getSeatIdByEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public com.norwood.mcheli.aircraft.MCH_EntitySeat getSeatByEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public net.minecraft.entity.Entity getEntityBySeatId(int);
    descriptor: (I)Lnet/minecraft/entity/Entity;

  public net.minecraft.entity.player.EntityPlayer getEntityByWeaponId(int);
    descriptor: (I)Lnet/minecraft/entity/player/EntityPlayer;

  public net.minecraft.entity.Entity getWeaponUserByWeaponName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lnet/minecraft/entity/Entity;

  protected void newSeats(int);
    descriptor: (I)V

  public com.norwood.mcheli.aircraft.MCH_EntitySeat getSeat(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;

  public void setSeat(int, com.norwood.mcheli.aircraft.MCH_EntitySeat);
    descriptor: (ILcom/norwood/mcheli/aircraft/MCH_EntitySeat;)V

  public boolean isValidSeatID(int);
    descriptor: (I)Z

  public void updateHitBoxPosition();
    descriptor: ()V

  public void updateSeatsPosition(double, double, double, boolean);
    descriptor: (DDDZ)V

  public int getClientPositionDelayCorrection();
    descriptor: ()I

  public void func_180426_a(double, double, double, float, float, int, boolean);
    descriptor: (DDDFFIZ)V

  public void updateRiderPosition(net.minecraft.entity.Entity, double, double, double);
    descriptor: (Lnet/minecraft/entity/Entity;DDD)V

  public void func_184232_k(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public net.minecraft.util.math.Vec3d calcOnTurretPos(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public boolean supportsDetachedTurretAim();
    descriptor: ()Z

  public void setDetachedWeaponAim(float, float);
    descriptor: (FF)V

  public void setDetachedWeaponAim(float, float, float, float);
    descriptor: (FFFF)V

  public void clearDetachedWeaponAim();
    descriptor: ()V

  public void setPacketWeaponUserAim(net.minecraft.entity.Entity, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;FF)V

  public void clearPacketWeaponUserAim();
    descriptor: ()V

  public float getPrevDetachedWeaponAimYaw();
    descriptor: ()F

  public float getPrevDetachedWeaponAimPitch();
    descriptor: ()F

  private boolean usesPacketWeaponUserAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private boolean usesDetachedWeaponAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public float getWeaponUserYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getWeaponUserYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getWeaponUserPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getWeaponUserPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getCurrentWeaponShotYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getCurrentWeaponShotYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float getCurrentWeaponShotPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public float getCurrentWeaponShotPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)F

  public float[] getCurrentWeaponShotDir(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)[F

  public float[] getCurrentWeaponShotDir(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)[F

  public net.minecraft.util.math.Vec3d getPredictedImpactPoint(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon getCurrentMountedWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;

  public boolean hasIndependentMountedAim(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean hasAnyIndependentMountedWeapon();
    descriptor: ()Z

  public float getCurrentWeaponRotationSpeed(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public net.minecraft.util.math.Vec3d getCurrentWeaponShotPos(net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getCurrentWeaponShotPos(net.minecraft.util.math.Vec3d, net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/entity/Entity;F)Lnet/minecraft/util/math/Vec3d;

  private float getWeaponRotationSpeed(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)F

  private float getWeaponRotationStep(com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)F

  public void setupAllRiderRenderPosition(float, net.minecraft.entity.player.EntityPlayer);
    descriptor: (FLnet/minecraft/entity/player/EntityPlayer;)V

  public net.minecraft.util.math.Vec3d getTransformedPosition(net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double);
    descriptor: (DDD)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(net.minecraft.util.math.Vec3d, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double, double, double, double);
    descriptor: (DDDDDD)Lnet/minecraft/util/math/Vec3d;

  public net.minecraft.util.math.Vec3d getTransformedPosition(double, double, double, double, double, double, boolean);
    descriptor: (DDDDDDZ)Lnet/minecraft/util/math/Vec3d;

  private float getRotSeatYaw();
    descriptor: ()F

  private net.minecraft.util.math.Vec3d getRotSeatTransformedOffset(net.minecraft.util.math.Vec3d, float);
    descriptor: (Lnet/minecraft/util/math/Vec3d;F)Lnet/minecraft/util/math/Vec3d;

  protected com.norwood.mcheli.aircraft.MCH_SeatInfo[] getSeatsInfo();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  protected void setSeatsInfo(com.norwood.mcheli.aircraft.MCH_SeatInfo[]);
    descriptor: ([Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)V

  public com.norwood.mcheli.aircraft.MCH_SeatInfo getSeatInfo(int);
    descriptor: (I)Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  public com.norwood.mcheli.aircraft.MCH_SeatInfo getSeatInfo(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;

  public int getSeatNum();
    descriptor: ()I

  protected void newSeatsPos();
    descriptor: ()V

  public void createSeats(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public boolean interactFirstSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void onMountPlayerSeat(com.norwood.mcheli.aircraft.MCH_EntitySeat, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;Lnet/minecraft/entity/Entity;)V

  public com.norwood.mcheli.weapon.MCH_WeaponInfo getWeaponInfoById(int);
    descriptor: (I)Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;

  public abstract boolean canMountWithNearEmptyMinecart();
    descriptor: ()Z

  protected void mountWithNearEmptyMinecart();
    descriptor: ()V

  public boolean isRidePlayer();
    descriptor: ()Z

  public void onUnmountPlayerSeat(com.norwood.mcheli.aircraft.MCH_EntitySeat, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntitySeat;Lnet/minecraft/entity/Entity;)V

  public boolean isCreatedSeats();
    descriptor: ()Z

  public void onUpdate_Seats();
    descriptor: ()V

  public void searchSeat();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public void setDead(boolean);
    descriptor: (Z)V

  public void unmountEntity();
    descriptor: ()V

  public net.minecraft.entity.Entity func_184187_bx();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public void startUnmountCrew();
    descriptor: ()V

  public void stopUnmountCrew();
    descriptor: ()V

  public void unmountCrew();
    descriptor: ()V

  public boolean isRepelling();
    descriptor: ()Z

  public void setRepellingStat(boolean);
    descriptor: (Z)V

  public net.minecraft.util.math.Vec3d getRopePos(int);
    descriptor: (I)Lnet/minecraft/util/math/Vec3d;

  private void startRepelling();
    descriptor: ()V

  private void stopRepelling();
    descriptor: ()V

  public boolean canStartRepelling();
    descriptor: ()Z

  public boolean unmountCrew(boolean);
    descriptor: (Z)Z

  protected net.minecraft.util.math.Vec3d getUnmountPos(com.norwood.mcheli.aircraft.MCH_SeatInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)Lnet/minecraft/util/math/Vec3d;

  public void setUnmountPosition(net.minecraft.entity.Entity, com.norwood.mcheli.aircraft.MCH_SeatInfo);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/aircraft/MCH_SeatInfo;)V

  public void unmountEntityFromSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void ejectSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void ejectSeatSub(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public boolean canEjectSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public int getNumEjectionSeat();
    descriptor: ()I

  public void mountMobToSeats();
    descriptor: ()V

  public void mountEntityToRack();
    descriptor: ()V

  public void unmountEntityFromRack();
    descriptor: ()V

  public void dropEntityParachute(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void rideRack();
    descriptor: ()V

  public boolean canPutToRack();
    descriptor: ()Z

  public boolean canDownFromRack();
    descriptor: ()Z

  public void checkRideRack();
    descriptor: ()V

  public boolean canRideRack();
    descriptor: ()Z

  public boolean canRideAircraft(com.norwood.mcheli.aircraft.MCH_EntityAircraft, int, com.norwood.mcheli.aircraft.MCH_SeatRackInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;ILcom/norwood/mcheli/aircraft/MCH_SeatRackInfo;)Z

  private boolean checkNestedRiders();
    descriptor: ()Z

  public boolean isMountedEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public net.minecraft.entity.player.EntityPlayer getFirstMountPlayer();
    descriptor: ()Lnet/minecraft/entity/player/EntityPlayer;

  public boolean isMountedSameTeamEntity(net.minecraft.entity.EntityLivingBase);
    descriptor: (Lnet/minecraft/entity/EntityLivingBase;)Z

  public boolean isMountedEntity(int);
    descriptor: (I)Z

  public void onInteractFirst(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public boolean notOnSameTeam(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean processInitialInteract(net.minecraft.entity.player.EntityPlayer, boolean, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;ZLnet/minecraft/util/EnumHand;)Z

  public boolean func_184230_a(net.minecraft.entity.player.EntityPlayer, net.minecraft.util.EnumHand);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z

  public boolean canRideSeatOrRack(int, net.minecraft.entity.Entity);
    descriptor: (ILnet/minecraft/entity/Entity;)Z

  public void updateClientSettings(int);
    descriptor: (I)V

  public boolean canLockEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void switchNextSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void switchPrevSeat(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public net.minecraft.entity.Entity[] func_70021_al();
    descriptor: ()[Lnet/minecraft/entity/Entity;

  public float getSoundVolume();
    descriptor: ()F

  public float getSoundPitch();
    descriptor: ()F

  public abstract java.lang.String getDefaultSoundName();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getSoundName();
    descriptor: ()Ljava/lang/String;

  public boolean isSkipNormalRender();
    descriptor: ()Z

  public boolean isRenderBullet(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z

  public boolean isCameraView(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void updateCamera(double, double, double);
    descriptor: (DDD)V

  public void updateCameraRotate(float, float);
    descriptor: (FF)V

  public void updatePartCameraRotate();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_EntityTvMissile getTVMissile();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;

  public void setTVMissile(com.norwood.mcheli.weapon.MCH_EntityTvMissile);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityTvMissile;)V

  public com.norwood.mcheli.weapon.MCH_WeaponSet[] createWeapon(int);
    descriptor: (I)[Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void switchWeapon(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public void updateWeaponID(int, int);
    descriptor: (II)V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getWeaponByName(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void reloadAllWeapon();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getFirstSeatWeapon();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public void initCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public void initPilotWeapon();
    descriptor: ()V

  public com.norwood.mcheli.weapon.MCH_WeaponSet getCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public com.norwood.mcheli.weapon.MCH_WeaponSet getWeapon(int);
    descriptor: (I)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public int getWeaponIDBySeatID(int);
    descriptor: (I)I

  public double getLandInDistance(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)D

  public boolean useCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean prepareCurrentWeapon(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean useCurrentWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  public boolean useDefenseWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  private boolean useAssignedWeapon(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponSet);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponSet;)Z

  public void switchCurrentWeaponMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getWeaponNum();
    descriptor: ()I

  public int getCurrentWeaponID(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public int getNextWeaponID(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  public int getWeaponSeatID(com.norwood.mcheli.weapon.MCH_WeaponInfo, com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)I

  public boolean isMissileCameraMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilotReloading();
    descriptor: ()Z

  public int getUsedWeaponStat();
    descriptor: ()I

  public boolean isWeaponOnCooldown(com.norwood.mcheli.weapon.MCH_WeaponSet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;I)Z

  public void updateWeapons();
    descriptor: ()V

  public void updateWeaponsRotation();
    descriptor: ()V

  private float getWeaponMinPitch(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)F

  private float getWeaponMaxPitch(com.norwood.mcheli.aircraft.MCH_AircraftInfo$Weapon);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo$Weapon;)F

  private void spawnParticleMuzzleFlash(net.minecraft.world.World, com.norwood.mcheli.weapon.MCH_WeaponInfo, double, double, double, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/world/World;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;DDDLnet/minecraft/util/math/Vec3d;)V

  private void updateWeaponBay();
    descriptor: ()V

  public int getMaxHitStatus();
    descriptor: ()I

  public void hitBullet();
    descriptor: ()V

  public void initRotationYaw(float);
    descriptor: (F)V

  public com.norwood.mcheli.aircraft.MCH_AircraftInfo getAcInfo();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;

  public void setAcInfo(com.norwood.mcheli.aircraft.MCH_AircraftInfo);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;)V

  public abstract net.minecraft.item.Item getItem();
    descriptor: ()Lnet/minecraft/item/Item;

  public com.norwood.mcheli.aircraft.MCH_BoundingBox[] createExtraBoundingBox();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_BoundingBox;

  private java.lang.String buildERAStateString();
    descriptor: ()Ljava/lang/String;

  private void applyERAStateString(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  private void syncERAStateWatcher(boolean);
    descriptor: (Z)V

  private void updateERAStateFromWatcher();
    descriptor: ()V

  public void recoverERAByMaintenance();
    descriptor: ()V

  public net.minecraft.entity.Entity[] createParts();
    descriptor: ()[Lnet/minecraft/entity/Entity;

  public void updateUAV();
    descriptor: ()V

  private void updateClientUavStation();
    descriptor: ()V

  public int getUavControlRange();
    descriptor: ()I

  public double getUavSignalStrength();
    descriptor: ()D

  private void updateServerUavStation();
    descriptor: ()V

  public void switchGunnerMode(boolean);
    descriptor: (Z)V

  public boolean canSwitchGunnerMode();
    descriptor: ()Z

  public boolean canSwitchGunnerModeOtherSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void switchGunnerModeOtherSeat(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public void switchHoveringMode(boolean);
    descriptor: (Z)V

  public boolean canSwitchHoveringMode();
    descriptor: ()Z

  public boolean isHovering();
    descriptor: ()Z

  public boolean getIsGunnerMode(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilot(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean isPilotOrControlOperator(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public boolean canSwitchFreeLook();
    descriptor: ()Z

  public boolean isFreeLookMode();
    descriptor: ()Z

  public void switchFreeLookMode(boolean);
    descriptor: (Z)V

  public void switchFreeLookModeClient(boolean);
    descriptor: (Z)V

  public boolean canSwitchGunnerFreeLook(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public boolean isGunnerLookMode(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)Z

  public void switchGunnerFreeLookMode(boolean);
    descriptor: (Z)V

  public void switchGunnerFreeLookMode();
    descriptor: ()V

  public void updateParts(int);
    descriptor: (I)V

  public float getUnfoldLandingGearThrottle();
    descriptor: ()F

  private int getPartStatus();
    descriptor: ()I

  private void setPartStatus(int);
    descriptor: (I)V

  protected void initPartRotation(float, float);
    descriptor: (FF)V

  public int getLastPartStatusMask();
    descriptor: ()I

  protected com.norwood.mcheli.aircraft.MCH_EntityAircraft$WeaponBay[] createWeaponBays();
    descriptor: ()[Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft$WeaponBay;

  protected com.norwood.mcheli.aircraft.MCH_Parts createHatch();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public boolean haveHatch();
    descriptor: ()Z

  public boolean canUnfoldHatch();
    descriptor: ()Z

  public boolean canFoldHatch();
    descriptor: ()Z

  public void foldHatch(boolean);
    descriptor: (Z)V

  public void foldHatch(boolean, boolean);
    descriptor: (ZZ)V

  public float getHatchRotation();
    descriptor: ()F

  public float getPrevHatchRotation();
    descriptor: ()F

  public void foldLandingGear();
    descriptor: ()V

  public void unfoldLandingGear();
    descriptor: ()V

  public boolean canFoldLandingGear();
    descriptor: ()Z

  public boolean canUnfoldLandingGear();
    descriptor: ()Z

  public boolean isLandingGearFolded();
    descriptor: ()Z

  protected com.norwood.mcheli.aircraft.MCH_Parts createLandingGear();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public float getLandingGearRotation();
    descriptor: ()F

  public float getPrevLandingGearRotation();
    descriptor: ()F

  public int getVtolMode();
    descriptor: ()I

  public void openCanopy();
    descriptor: ()V

  public void openCanopy_EjectSeat();
    descriptor: ()V

  public void closeCanopy();
    descriptor: ()V

  public boolean getCanopyStat();
    descriptor: ()Z

  public boolean isCanopyClose();
    descriptor: ()Z

  public float getCanopyRotation();
    descriptor: ()F

  public float getPrevCanopyRotation();
    descriptor: ()F

  protected com.norwood.mcheli.aircraft.MCH_Parts createCanopy();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_Parts;

  public boolean hasBrake();
    descriptor: ()Z

  public boolean getBrake();
    descriptor: ()Z

  public void setBrake(boolean);
    descriptor: (Z)V

  public boolean getGunnerStatus();
    descriptor: ()Z

  public void setGunnerStatus(boolean);
    descriptor: (Z)V

  public int func_70302_i_();
    descriptor: ()I

  public boolean func_145818_k_();
    descriptor: ()Z

  public com.norwood.mcheli.chain.MCH_EntityChain getTowChainEntity();
    descriptor: ()Lcom/norwood/mcheli/chain/MCH_EntityChain;

  public com.norwood.mcheli.chain.MCH_EntityChain getTowedChainEntity();
    descriptor: ()Lcom/norwood/mcheli/chain/MCH_EntityChain;

  public void func_174826_a(net.minecraft.util.math.AxisAlignedBB);
    descriptor: (Lnet/minecraft/util/math/AxisAlignedBB;)V

  public double getX();
    descriptor: ()D

  public double getY();
    descriptor: ()D

  public double getZ();
    descriptor: ()D

  public net.minecraft.entity.Entity getEntity();
    descriptor: ()Lnet/minecraft/entity/Entity;

  public java.lang.String getNameOnMyRadar(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Ljava/lang/String;

  public java.lang.String getNameOnMyRadar(com.norwood.mcheli.EntityInfo);
    descriptor: (Lcom/norwood/mcheli/EntityInfo;)Ljava/lang/String;

  public boolean isSmallUAV();
    descriptor: ()Z

  public net.minecraft.util.math.AxisAlignedBB func_184177_bl();
    descriptor: ()Lnet/minecraft/util/math/AxisAlignedBB;

  private boolean hasFluidTank();
    descriptor: ()Z

  public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Z

  public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T>, net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraftforge/common/capabilities/Capability;Lnet/minecraft/util/EnumFacing;)Ljava/lang/Object;

  public net.minecraftforge.fluids.capability.IFluidTankProperties[] getTankProperties();
    descriptor: ()[Lnet/minecraftforge/fluids/capability/IFluidTankProperties;

  public int fill(net.minecraftforge.fluids.FluidStack, boolean);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;Z)I

  public net.minecraftforge.fluids.FluidStack drain(net.minecraftforge.fluids.FluidStack, boolean);
    descriptor: (Lnet/minecraftforge/fluids/FluidStack;Z)Lnet/minecraftforge/fluids/FluidStack;

  public boolean canUseChaff();
    descriptor: ()Z

  public boolean useChaff();
    descriptor: ()Z

  public boolean isChaffUsing();
    descriptor: ()Z

  public boolean useAPS();
    descriptor: ()Z

  public boolean canUseAPS();
    descriptor: ()Z

  public boolean haveAPS();
    descriptor: ()Z

  public com.cleanroommc.modularui.screen.ModularPanel buildUI(com.norwood.mcheli.factories.AircraftGuiData, com.cleanroommc.modularui.value.sync.PanelSyncManager, com.cleanroommc.modularui.screen.UISettings);
    descriptor: (Lcom/norwood/mcheli/factories/AircraftGuiData;Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;Lcom/cleanroommc/modularui/screen/UISettings;)Lcom/cleanroommc/modularui/screen/ModularPanel;

  public com.cleanroommc.modularui.screen.ModularScreen createScreen(com.norwood.mcheli.factories.AircraftGuiData, com.cleanroommc.modularui.screen.ModularPanel);
    descriptor: (Lcom/norwood/mcheli/factories/AircraftGuiData;Lcom/cleanroommc/modularui/screen/ModularPanel;)Lcom/cleanroommc/modularui/screen/ModularScreen;

  public net.minecraftforge.fluids.FluidStack drain(int, boolean);
    descriptor: (IZ)Lnet/minecraftforge/fluids/FluidStack;

  public void resetAirburstDistance(net.minecraft.entity.player.EntityPlayer, com.norwood.mcheli.weapon.MCH_WeaponBase);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;Lcom/norwood/mcheli/weapon/MCH_WeaponBase;)V

  public void manualReloadForPlayer(net.minecraft.entity.player.EntityPlayer);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayer;)V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public java.lang.String getTranslationKey();
    descriptor: ()Ljava/lang/String;

  public double getCurrentSpeed();
    descriptor: ()D

  public java.lang.String getNameOnOtherRadar(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Ljava/lang/String;

  public float getLastRiderYaw();
    descriptor: ()F

  public float getPrevLastRiderYaw();
    descriptor: ()F

  public float getLastRiderPitch();
    descriptor: ()F

  public float getPrevLastRiderPitch();
    descriptor: ()F

  public com.norwood.mcheli.weapon.MCH_WeaponSet[] getWeapons();
    descriptor: ()[Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  public int getHitStatus();
    descriptor: ()I

  public double getPrevCurrentThrottle();
    descriptor: ()D

  public int getRadarRotate();
    descriptor: ()I

  public int getCameraId();
    descriptor: ()I

  public boolean isDetachedWeaponAimActive();
    descriptor: ()Z

  public float getDetachedWeaponAimYaw();
    descriptor: ()F

  public float getDetachedWeaponAimPitch();
    descriptor: ()F

  public void setTowedChainEntity(com.norwood.mcheli.chain.MCH_EntityChain);
    descriptor: (Lcom/norwood/mcheli/chain/MCH_EntityChain;)V

  public boolean isHoveringMode();
    descriptor: ()Z

  public void setModeSwitchCooldown(int);
    descriptor: (I)V

  public int getModeSwitchCooldown();
    descriptor: ()I

  public com.cleanroommc.modularui.screen.ModularPanel buildUI(com.cleanroommc.modularui.factory.GuiData, com.cleanroommc.modularui.value.sync.PanelSyncManager, com.cleanroommc.modularui.screen.UISettings);
    descriptor: (Lcom/cleanroommc/modularui/factory/GuiData;Lcom/cleanroommc/modularui/value/sync/PanelSyncManager;Lcom/cleanroommc/modularui/screen/UISettings;)Lcom/cleanroommc/modularui/screen/ModularPanel;

  public com.cleanroommc.modularui.screen.ModularScreen createScreen(com.cleanroommc.modularui.factory.GuiData, com.cleanroommc.modularui.screen.ModularPanel);
    descriptor: (Lcom/cleanroommc/modularui/factory/GuiData;Lcom/cleanroommc/modularui/screen/ModularPanel;)Lcom/cleanroommc/modularui/screen/ModularScreen;

  private boolean lambda$updateFuel$0(net.minecraftforge.fluids.capability.IFluidTankProperties);
    descriptor: (Lnet/minecraftforge/fluids/capability/IFluidTankProperties;)Z

  private static boolean lambda$updateNoCollisionEntities$1(java.lang.Integer);
    descriptor: (Ljava/lang/Integer;)Z

  private java.lang.Integer lambda$updateNoCollisionEntities$0(net.minecraft.entity.Entity, java.lang.Integer);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/lang/Integer;)Ljava/lang/Integer;

  static {};
    descriptor: ()V

  private static int jvmdowngrader$switch$getNameOnMyRadar$0(com.norwood.mcheli.RadarType, int);
    descriptor: (Lcom/norwood/mcheli/RadarType;I)I

  private static java.lang.String jvmdowngrader$concat$$init$$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$unmount$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$setSeat$1(int, boolean, boolean);
    descriptor: (IZZ)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$mountWithNearEmptyMinecart$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$setDead$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$unmountEntity$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$switchWeapon$1(int, int);
    descriptor: (II)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$updateWeaponID$1(int, int);
    descriptor: (II)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$initCurrentWeapon$1(int);
    descriptor: (I)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$getTranslationKey$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$jvmdowngrader$switch$getNameOnMyRadar$0$1(int, int);
    descriptor: (II)Ljava/lang/String;
}
Compiled from "MCH_EntityBaseBullet.java"
public abstract class com.norwood.mcheli.weapon.MCH_EntityBaseBullet extends com.norwood.mcheli.wrapper.W_Entity {
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Integer> TARGET_ID;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> INFO_NAME;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.String> BULLET_MODEL;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  private net.minecraft.util.math.Vec3d standaloneDesignation;
    descriptor: Lnet/minecraft/util/math/Vec3d;
  private static final net.minecraft.network.datasync.DataParameter<java.lang.Byte> BOMBLET_FLAG;
    descriptor: Lnet/minecraft/network/datasync/DataParameter;
  public net.minecraft.entity.Entity shootingEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public net.minecraft.entity.Entity shootingAircraft;
    descriptor: Lnet/minecraft/entity/Entity;
  public int explosionPower;
    descriptor: I
  public int explosionPowerInWater;
    descriptor: I
  public double acceleration;
    descriptor: D
  public double accelerationFactor;
    descriptor: D
  public net.minecraft.entity.Entity targetEntity;
    descriptor: Lnet/minecraft/entity/Entity;
  public int piercing;
    descriptor: I
  public int delayFuse;
    descriptor: I
  public int sprinkleTime;
    descriptor: I
  public byte isBomblet;
    descriptor: B
  public double prevPosX2;
    descriptor: D
  public double prevPosY2;
    descriptor: D
  public double prevPosZ2;
    descriptor: D
  public double prevMotionX;
    descriptor: D
  public double prevMotionY;
    descriptor: D
  public double prevMotionZ;
    descriptor: D
  public boolean antiFlareUse;
    descriptor: Z
  public int antiFlareTick;
    descriptor: I
  public int numLockedChaff;
    descriptor: I
  public int airburstDist;
    descriptor: I
  boolean doingTopAttack;
    descriptor: Z
  boolean speedAddedFromAircraft;
    descriptor: Z
  private int countOnUpdate;
    descriptor: I
  private int power;
    descriptor: I
  private com.norwood.mcheli.weapon.MCH_WeaponInfo weaponInfo;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;
  private com.norwood.mcheli.weapon.MCH_BulletModel model;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_BulletModel;
  private double airburstTravelled;
    descriptor: D
  private boolean airburstTriggered;
    descriptor: Z
  private boolean aheadTriggered;
    descriptor: Z
  private int spawnedBulletNum;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_EntityBaseBullet(net.minecraft.world.World);
    descriptor: (Lnet/minecraft/world/World;)V

  public com.norwood.mcheli.weapon.MCH_EntityBaseBullet(net.minecraft.world.World, double, double, double, double, double, double, float, float, double);
    descriptor: (Lnet/minecraft/world/World;DDDDDDFFD)V

  public boolean isChunkLoadingEnabled();
    descriptor: ()Z

  public void func_70012_b(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void func_70080_a(double, double, double, float, float);
    descriptor: (DDDFF)V

  protected void func_70101_b(float, float);
    descriptor: (FF)V

  public void func_180426_a(double, double, double, float, float, int, boolean);
    descriptor: (DDDFFIZ)V

  protected void func_70088_a();
    descriptor: ()V

  public java.lang.String func_70005_c_();
    descriptor: ()Ljava/lang/String;

  public void setName(java.lang.String);
    descriptor: (Ljava/lang/String;)V

  public com.norwood.mcheli.weapon.MCH_WeaponInfo getInfo();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;

  public void onSetWeasponInfo();
    descriptor: ()V

  public void func_70106_y();
    descriptor: ()V

  public void setBomblet();
    descriptor: ()V

  public byte getBomblet();
    descriptor: ()B

  public void setTargetEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public int getTargetEntityID();
    descriptor: ()I

  public com.norwood.mcheli.weapon.MCH_BulletModel getBulletModel();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_BulletModel;

  public abstract com.norwood.mcheli.weapon.MCH_BulletModel getDefaultBulletModel();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_BulletModel;

  void setStandaloneFlight(java.lang.String, net.minecraft.util.math.Vec3d);
    descriptor: (Ljava/lang/String;Lnet/minecraft/util/math/Vec3d;)V

  boolean isStandaloneFlight();
    descriptor: ()Z

  public void sprinkleBomblet();
    descriptor: ()V

  public void spawnParticle(java.lang.String, int, float);
    descriptor: (Ljava/lang/String;IF)V

  public void clearCountOnUpdate();
    descriptor: ()V

  public boolean func_70112_a(double);
    descriptor: (D)Z

  public void setParameterFromWeapon(com.norwood.mcheli.weapon.MCH_WeaponBase, net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponBase;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  public void setParameterFromWeapon(com.norwood.mcheli.weapon.MCH_EntityBaseBullet, net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityBaseBullet;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  public void setAirburstDist(int);
    descriptor: (I)V

  public void setMotion(double, double, double);
    descriptor: (DDD)V

  public boolean usingFlareOfTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void guidanceToTarget(double, double, double);
    descriptor: (DDD)V

  public void guidanceToTarget(double, double, double, float);
    descriptor: (DDDF)V

  protected void guidanceToTarget(double, double, double, float, net.minecraft.entity.Entity);
    descriptor: (DDDFLnet/minecraft/entity/Entity;)V

  public boolean checkValid();
    descriptor: ()Z

  public float getGravity();
    descriptor: ()F

  public float getGravityInWater();
    descriptor: ()F

  public void func_70071_h_();
    descriptor: ()V

  private void onUpdateAirburst();
    descriptor: ()V

  private void onUpdateProximityFuse();
    descriptor: ()V

  private void onUpdateSpreader();
    descriptor: ()V

  public void updateSplash();
    descriptor: ()V

  public void onUpdateTimeout();
    descriptor: ()V

  public void onUpdateBomblet();
    descriptor: ()V

  public void boundBullet(net.minecraft.util.EnumFacing);
    descriptor: (Lnet/minecraft/util/EnumFacing;)V

  protected void onUpdateCollided();
    descriptor: ()V

  public boolean canBeCollidedEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  public void notifyHitBullet();
    descriptor: ()V

  public void spawnBlockPar(net.minecraft.util.math.RayTraceResult, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/BlockPos;)V

  protected void onImpact(net.minecraft.util.math.RayTraceResult, float);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;F)V

  public void spawnIronCurtainParticle(net.minecraft.util.math.RayTraceResult, net.minecraft.util.math.BlockPos);
    descriptor: (Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/BlockPos;)V

  public void onImpactEntity(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  public void newFAExplosion(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void newExplosion(double, double, double, float, float, boolean);
    descriptor: (DDDFFZ)V

  public void newExplosion(double, double, double, float, float, float, float, boolean);
    descriptor: (DDDFFFFZ)V

  public void playExplosionSound();
    descriptor: ()V

  private void processHBMExplosion(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void func_70014_b(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public void func_70037_a(net.minecraft.nbt.NBTTagCompound);
    descriptor: (Lnet/minecraft/nbt/NBTTagCompound;)V

  public boolean func_70067_L();
    descriptor: ()Z

  public float func_70111_Y();
    descriptor: ()F

  public boolean func_70097_a(net.minecraft.util.DamageSource, float);
    descriptor: (Lnet/minecraft/util/DamageSource;F)Z

  public float getShadowSize();
    descriptor: ()F

  public float func_70013_c();
    descriptor: ()F

  public int func_70070_b();
    descriptor: ()I

  protected void scanForTargets();
    descriptor: ()V

  public void clientSetTargetEntity(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private boolean isFriendlyFire(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private double handleChaff(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)D

  private boolean isValidAATarget(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z

  private boolean isValidATTarget(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z

  private double calculateAngle(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;)D

  public int getCountOnUpdate();
    descriptor: ()I

  public int getPower();
    descriptor: ()I

  public void setPower(int);
    descriptor: (I)V

  static {};
    descriptor: ()V

  private static int jvmdowngrader$switch$canBeCollidedEntity$0(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)I

  private static int jvmdowngrader$switch$scanForTargets$0(com.norwood.mcheli.weapon.MCH_EntityBaseBullet, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_EntityBaseBullet;I)I

  private static java.lang.String jvmdowngrader$concat$setTargetEntity$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$onUpdate$1(java.lang.String, java.lang.String);
    descriptor: (Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$onImpactEntity$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;

  private static java.lang.String jvmdowngrader$concat$jvmdowngrader$switch$canBeCollidedEntity$0$1(int, int);
    descriptor: (II)Ljava/lang/String;
}
Compiled from "WingmanTickHandler.java"
public class com.norwood.mcheli.wingman.handler.WingmanTickHandler {
  private static final double ARRIVAL_THRESHOLD;
    descriptor: D
  private static final double HOLD_THRESHOLD;
    descriptor: D
  private static final double LEADER_STOP_SPEED;
    descriptor: D
  private static final double AUTO_ATTACK_RANGE;
    descriptor: D
  private static final int POST_FIRE_ESCAPE_TICKS;
    descriptor: I
  private static final float MAX_YAW_RATE_PLANE;
    descriptor: F
  private static final float MAX_YAW_RATE_HELI;
    descriptor: F
  private static final float MAX_PITCH_RATE;
    descriptor: F
  private static final float MAX_ROLL_RATE;
    descriptor: F
  private static final float MAX_PITCH_UP;
    descriptor: F
  private static final float MAX_PITCH_DOWN;
    descriptor: F
  private final java.util.Map<java.util.UUID, java.lang.Integer> fireCooldowns;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.util.UUID, java.lang.Integer> postFireEscape;
    descriptor: Ljava/util/Map;
  private int boostDebugTick;
    descriptor: I
  private static final java.util.Set<java.util.UUID> enemyLoggedSet;
    descriptor: Ljava/util/Set;
  private static final double THROTTLE_BLEND_FAR;
    descriptor: D
  private static final double THROTTLE_BLEND_NEAR;
    descriptor: D
  private static final double BOOST_LEADER_MULT;
    descriptor: D
  private static final double BOOST_DIST_ON;
    descriptor: D
  private static final double BOOST_DIST_OFF;
    descriptor: D
  private static final double TAXI_SPEED;
    descriptor: D
  public com.norwood.mcheli.wingman.handler.WingmanTickHandler();
    descriptor: ()V

  private static double standoffForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static double altOffsetForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static double fireRangeForWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)D

  private static int fireCooldownForType(java.lang.String);
    descriptor: (Ljava/lang/String;)I

  public void onWorldTickStart(net.minecraftforge.fml.common.gameevent.TickEvent$WorldTickEvent);
    descriptor: (Lnet/minecraftforge/fml/common/gameevent/TickEvent$WorldTickEvent;)V

  private void steerToTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  private void applySiblingRepulsion(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry, float, float);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;FF)V

  private static boolean isFixedGunWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public void onWorldTickEnd(net.minecraftforge.fml.common.gameevent.TickEvent$WorldTickEvent);
    descriptor: (Lnet/minecraftforge/fml/common/gameevent/TickEvent$WorldTickEvent;)V

  private double[] computeMoveTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] applyLeaderClearance(double[], net.minecraft.entity.Entity);
    descriptor: ([DLnet/minecraft/entity/Entity;)[D

  private double[] computeAimTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeOrbitTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeApproachTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private double[] computeOverflyTarget(net.minecraft.entity.Entity, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)[D

  private static boolean isOrbitFireWeapon(java.lang.String, boolean);
    descriptor: (Ljava/lang/String;Z)Z

  private static boolean isBombWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  private double[] formationPos(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)[D

  private net.minecraft.entity.Entity resolveTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)Lnet/minecraft/entity/Entity;

  private static boolean isEnemy(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z

  private net.minecraft.entity.Entity findNearestHostile(net.minecraft.entity.Entity, double, java.util.Set<java.util.UUID>, java.util.List<net.minecraft.entity.Entity>);
    descriptor: (Lnet/minecraft/entity/Entity;DLjava/util/Set;Ljava/util/List;)Lnet/minecraft/entity/Entity;

  private java.util.List<net.minecraft.entity.Entity> getSiblings(java.util.UUID, net.minecraft.entity.Entity, net.minecraft.world.World);
    descriptor: (Ljava/util/UUID;Lnet/minecraft/entity/Entity;Lnet/minecraft/world/World;)Ljava/util/List;

  private java.util.Set<java.util.UUID> getTargetedUUIDs(java.util.UUID, net.minecraft.entity.Entity);
    descriptor: (Ljava/util/UUID;Lnet/minecraft/entity/Entity;)Ljava/util/Set;

  private void tryFire(net.minecraft.entity.Entity, net.minecraft.entity.Entity, net.minecraft.entity.Entity, float, float, java.lang.String);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;FFLjava/lang/String;)V

  private static boolean isHeavyWeapon(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  private com.norwood.mcheli.weapon.MCH_WeaponSet pickWeapon(com.norwood.mcheli.weapon.MCH_WeaponSet[], java.lang.String, boolean);
    descriptor: ([Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;Z)Lcom/norwood/mcheli/weapon/MCH_WeaponSet;

  private java.lang.String resolveWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Ljava/lang/String;

  private boolean matchesWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Z

  private void maintainEngineAdaptive(net.minecraft.entity.Entity, net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;D)V

  private void applySlotBoost(net.minecraft.entity.Entity, double, double, double, double, double);
    descriptor: (Lnet/minecraft/entity/Entity;DDDDD)V

  private void maintainEngine(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)V

  private void applyThrottle(net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/entity/Entity;D)V

  private double getEntityThrottle(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)D

  private void syncGear(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  private void autoGear(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/mission/AutonomousState;)V

  private static boolean isLeaderStopped(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void holdStop(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V

  private static boolean isTaxiingState(com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lcom/norwood/mcheli/wingman/mission/AutonomousState;)Z

  private static boolean isAfhThrottleState(com.norwood.mcheli.wingman.mission.AutonomousState);
    descriptor: (Lcom/norwood/mcheli/wingman/mission/AutonomousState;)Z

  private void taxiPushPosition(net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  private boolean isHelicopter(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private void forceVtolOff(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private void forceVtolOn(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  private float getCurrentRotYaw(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private float getCurrentRotPitch(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private void setRotYaw(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private void setRotPitch(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private float getCurrentRotRoll(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  private void setRotRoll(net.minecraft.entity.Entity, float);
    descriptor: (Lnet/minecraft/entity/Entity;F)V

  private net.minecraft.entity.Entity getMcheliRider(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lnet/minecraft/entity/Entity;

  private static boolean lambda$applySiblingRepulsion$0(java.util.Map$Entry, net.minecraft.entity.Entity);
    descriptor: (Ljava/util/Map$Entry;Lnet/minecraft/entity/Entity;)Z

  static {};
    descriptor: ()V
}
Compiled from "WingmanRegistry.java"
public class com.norwood.mcheli.wingman.wingman.WingmanRegistry {
  private static final java.util.Map<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry> entries;
    descriptor: Ljava/util/Map;
  public com.norwood.mcheli.wingman.wingman.WingmanRegistry();
    descriptor: ()V

  public static synchronized void put(java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry);
    descriptor: (Ljava/util/UUID;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)V

  public static synchronized void remove(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public static synchronized com.norwood.mcheli.wingman.wingman.WingmanEntry get(java.util.UUID);
    descriptor: (Ljava/util/UUID;)Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;

  public static synchronized java.util.Map<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry> snapshot();
    descriptor: ()Ljava/util/Map;

  public static synchronized int countForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)I

  public static synchronized void removeForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)V

  public static synchronized java.util.List<java.util.Map$Entry<java.util.UUID, com.norwood.mcheli.wingman.wingman.WingmanEntry>> snapshotForLeader(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Ljava/util/List;

  private static boolean lambda$removeForLeader$0(net.minecraft.entity.Entity, java.util.Map$Entry);
    descriptor: (Lnet/minecraft/entity/Entity;Ljava/util/Map$Entry;)Z

  static {};
    descriptor: ()V
}
Compiled from "WingmanEntry.java"
public class com.norwood.mcheli.wingman.wingman.WingmanEntry {
  public static final int ATK_NONE;
    descriptor: I
  public static final int ATK_MANUAL;
    descriptor: I
  public static final int ATK_AUTO;
    descriptor: I
  public com.norwood.mcheli.wingman.wingman.WingmanState state;
    descriptor: Lcom/norwood/mcheli/wingman/wingman/WingmanState;
  public net.minecraft.entity.Entity leader;
    descriptor: Lnet/minecraft/entity/Entity;
  public int formationSlot;
    descriptor: I
  public int attackMode;
    descriptor: I
  public java.util.UUID manualTargetId;
    descriptor: Ljava/util/UUID;
  public java.util.UUID currentAutoTarget;
    descriptor: Ljava/util/UUID;
  public int weaponSeat;
    descriptor: I
  public java.lang.String weaponType;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.wingman.mission.AutonomousState autoState;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public java.util.List<com.norwood.mcheli.wingman.mission.MissionNode> mission;
    descriptor: Ljava/util/List;
  public int missionIndex;
    descriptor: I
  public int missionNodeTimer;
    descriptor: I
  public double autoTargetX;
    descriptor: D
  public double autoTargetY;
    descriptor: D
  public double autoTargetZ;
    descriptor: D
  public com.norwood.mcheli.wingman.mission.MissionOrder order;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionOrder;
  public int orderTimer;
    descriptor: I
  public double orbitAngle;
    descriptor: D
  public int strikePassesRemaining;
    descriptor: I
  public java.lang.String assignedParkingId;
    descriptor: Ljava/lang/String;
  public java.lang.String departureRouteId;
    descriptor: Ljava/lang/String;
  public java.util.List<java.lang.String> taxiWpQueue;
    descriptor: Ljava/util/List;
  public int taxiWpIndex;
    descriptor: I
  public int reconMobCount;
    descriptor: I
  public java.lang.String rtbReason;
    descriptor: Ljava/lang/String;
  public int diagTick;
    descriptor: I
  public boolean vtolHoverMode;
    descriptor: Z
  public int vtolNozzleMode;
    descriptor: I
  public boolean vtolOnSent;
    descriptor: Z
  public double taxiPreX;
    descriptor: D
  public double taxiPreZ;
    descriptor: D
  public double landingRollSpeed;
    descriptor: D
  public float parkingHeadingYaw;
    descriptor: F
  public double groundRollY;
    descriptor: D
  public boolean isAutonomous();
    descriptor: ()Z

  public boolean hasOrder();
    descriptor: ()Z

  public com.norwood.mcheli.wingman.mission.MissionNode currentNode();
    descriptor: ()Lcom/norwood/mcheli/wingman/mission/MissionNode;

  public void advanceMission();
    descriptor: ()V

  public com.norwood.mcheli.wingman.wingman.WingmanEntry(net.minecraft.entity.Entity, int);
    descriptor: (Lnet/minecraft/entity/Entity;I)V

  public com.norwood.mcheli.wingman.wingman.WingmanEntry();
    descriptor: ()V
}
Compiled from "MissionType.java"
public final class com.norwood.mcheli.wingman.mission.MissionType extends java.lang.Enum<com.norwood.mcheli.wingman.mission.MissionType> {
  public static final com.norwood.mcheli.wingman.mission.MissionType CAP;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType CAS;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType STRIKE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType ESCORT;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType RECON;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static final com.norwood.mcheli.wingman.mission.MissionType FERRY;
    descriptor: Lcom/norwood/mcheli/wingman/mission/MissionType;
  private static final com.norwood.mcheli.wingman.mission.MissionType[] $VALUES;
    descriptor: [Lcom/norwood/mcheli/wingman/mission/MissionType;
  public static com.norwood.mcheli.wingman.mission.MissionType[] values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/MissionType;

  public static com.norwood.mcheli.wingman.mission.MissionType valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/wingman/mission/MissionType;

  private com.norwood.mcheli.wingman.mission.MissionType();
    descriptor: (Ljava/lang/String;I)V

  public boolean isExclusive();
    descriptor: ()Z

  public java.util.Set<java.lang.String> defaultWeapons();
    descriptor: ()Ljava/util/Set;

  public java.lang.String displayName();
    descriptor: ()Ljava/lang/String;

  private static com.norwood.mcheli.wingman.mission.MissionType[] $values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/MissionType;

  static {};
    descriptor: ()V
}
Compiled from "AutonomousState.java"
public final class com.norwood.mcheli.wingman.mission.AutonomousState extends java.lang.Enum<com.norwood.mcheli.wingman.mission.AutonomousState> {
  public static final com.norwood.mcheli.wingman.mission.AutonomousState NONE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAXI_OUT;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ALIGN;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAKEOFF_ROLL;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CLIMB;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ENROUTE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ATTACK;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState LOITER;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState DESCEND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_DOWNWIND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_BASE;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState CIRCUIT_FINAL;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState LANDING;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TAXI_IN;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState PARKED;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState TRANSIT_TO;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState ON_STATION;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState STRIKE_PASS;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState RTB;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState VTOL_TAKEOFF;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static final com.norwood.mcheli.wingman.mission.AutonomousState VTOL_LAND;
    descriptor: Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  private static final com.norwood.mcheli.wingman.mission.AutonomousState[] $VALUES;
    descriptor: [Lcom/norwood/mcheli/wingman/mission/AutonomousState;
  public static com.norwood.mcheli.wingman.mission.AutonomousState[] values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  public static com.norwood.mcheli.wingman.mission.AutonomousState valueOf(java.lang.String);
    descriptor: (Ljava/lang/String;)Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  private com.norwood.mcheli.wingman.mission.AutonomousState();
    descriptor: (Ljava/lang/String;I)V

  private static com.norwood.mcheli.wingman.mission.AutonomousState[] $values();
    descriptor: ()[Lcom/norwood/mcheli/wingman/mission/AutonomousState;

  static {};
    descriptor: ()V
}
Compiled from "MCH_AdvancedRadarServerManager.java"
public final class com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager {
  private static final int SCAN_INTERVAL_TICKS;
    descriptor: I
  private static final long DEBUG_SUMMARY_INTERVAL_TICKS;
    descriptor: J
  private static final int MIN_TRACK_MEMORY_SECONDS;
    descriptor: I
  private static final int MAX_TRACK_MEMORY_SECONDS;
    descriptor: I
  private static final com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager INSTANCE;
    descriptor: Lcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager;
  private final java.util.Map<com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$SensorKey, com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$SensorTracks> sensorTracks;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.util.UUID, com.norwood.mcheli.aircraft.MCH_EntityAircraft> ppiSubscribers;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.util.UUID, java.lang.Long> lastPacketSentTick;
    descriptor: Ljava/util/Map;
  private final java.util.Map<java.util.UUID, com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$PpiDesignation> ppiDesignations;
    descriptor: Ljava/util/Map;
  private boolean registered;
    descriptor: Z
  private boolean rwrDisabledAfterFailure;
    descriptor: Z
  private boolean rwrFailureReported;
    descriptor: Z
  private long serverTick;
    descriptor: J
  private long snapshotSequence;
    descriptor: J
  private long lastDebugSummaryTick;
    descriptor: J
  private com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager();
    descriptor: ()V

  public static com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager getInstance();
    descriptor: ()Lcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager;

  public static synchronized void register();
    descriptor: ()V

  public java.util.List<com.norwood.mcheli.aircraft.radar.MCH_RadarTrack> getTracksForSensor(java.lang.String, int, int);
    descriptor: (Ljava/lang/String;II)Ljava/util/List;

  public static int getPpiSubscriptionCount();
    descriptor: ()I

  public static boolean isPpiSubscribed(java.util.UUID);
    descriptor: (Ljava/util/UUID;)Z

  public static int getPacketIntervalTicks();
    descriptor: ()I

  public static boolean isValidRadarOperator(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Z

  public static void subscribePpi(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)V

  public static void clearPpi(java.util.UUID);
    descriptor: (Ljava/util/UUID;)V

  public static boolean canLockPpiTrack(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;I)Z

  private com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$SensorTracks tracksFor(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Lcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager$SensorTracks;

  private boolean isFreshLocalTrack(com.norwood.mcheli.aircraft.MCH_EntityAircraft, int);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;I)Z

  public static void setPpiDesignation(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;Lnet/minecraft/entity/Entity;)V

  public static net.minecraft.entity.Entity getPpiDesignation(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Lnet/minecraft/entity/Entity;

  public void onServerTick(net.minecraftforge.fml.common.gameevent.TickEvent$ServerTickEvent);
    descriptor: (Lnet/minecraftforge/fml/common/gameevent/TickEvent$ServerTickEvent;)V

  private void runRwrSafely();
    descriptor: ()V

  private void scanLoadedWorlds();
    descriptor: ()V

  private void sendSubscribedSnapshots();
    descriptor: ()V

  private java.util.List<com.norwood.mcheli.networking.packet.PacketAdvancedRadarTracks$TrackDto> buildPacketTracks(net.minecraft.entity.player.EntityPlayerMP, com.norwood.mcheli.aircraft.MCH_EntityAircraft, int);
    descriptor: (Lnet/minecraft/entity/player/EntityPlayerMP;Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;I)Ljava/util/List;

  private int getTrackCount(net.minecraft.world.WorldServer);
    descriptor: (Lnet/minecraft/world/WorldServer;)I

  private static long getTrackMemoryTicks();
    descriptor: ()J

  private static boolean isRadarActive(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)Z

  private static boolean isRadarInvisible(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static boolean isRadarTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Z

  private static double getClosureRate(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)D

  private static com.norwood.mcheli.aircraft.radar.MCH_RadarTrack$NctrClassification classifyTarget(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)Lcom/norwood/mcheli/aircraft/radar/MCH_RadarTrack$NctrClassification;

  private static com.norwood.mcheli.aircraft.radar.MCH_RadarSignalModel$Result evaluateContact(com.norwood.mcheli.aircraft.MCH_EntityAircraft, net.minecraft.entity.Entity, com.norwood.mcheli.aircraft.MCH_AircraftInfo, double);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/aircraft/MCH_AircraftInfo;D)Lcom/norwood/mcheli/aircraft/radar/MCH_RadarSignalModel$Result;

  private static void mergeObservation(java.util.Map<java.lang.Integer, com.norwood.mcheli.aircraft.radar.MCH_RadarTrack$Observation>, com.norwood.mcheli.aircraft.radar.MCH_RadarTrack$Observation);
    descriptor: (Ljava/util/Map;Lcom/norwood/mcheli/aircraft/radar/MCH_RadarTrack$Observation;)V

  private static double normalizeAngle(double);
    descriptor: (D)D

  private java.lang.Boolean lambda$buildPacketTracks$0(com.norwood.mcheli.aircraft.MCH_EntityAircraft, com.norwood.mcheli.aircraft.radar.MCH_RadarTrack);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;Lcom/norwood/mcheli/aircraft/radar/MCH_RadarTrack;)Ljava/lang/Boolean;

  private static com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$SensorTracks lambda$scanLoadedWorlds$0(long, com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$SensorKey);
    descriptor: (JLcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager$SensorKey;)Lcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager$SensorTracks;

  private boolean lambda$onServerTick$0(com.norwood.mcheli.aircraft.radar.MCH_AdvancedRadarServerManager$PpiDesignation);
    descriptor: (Lcom/norwood/mcheli/aircraft/radar/MCH_AdvancedRadarServerManager$PpiDesignation;)Z

  static {};
    descriptor: ()V
}
```

## CAP candidate native weapon API verification 2026-12-09
Command: javap -p -s against McHeliCE candidate dev API, production SHA-256 CB363DF5F6DFBBB83BFD85519212B69C56C75C78C1EF4F5F66151EC82C98D50D. Raw output follows. Existing Wingman resolveTarget/tryFire interception descriptors are recorded above; no additional hook is introduced by this inspection.

Compiled from "MCH_WeaponAAMissile.java"
public class com.norwood.mcheli.weapon.MCH_WeaponAAMissile extends com.norwood.mcheli.weapon.MCH_WeaponEntitySeeker {
  public com.norwood.mcheli.weapon.MCH_WeaponAAMissile(net.minecraft.world.World, net.minecraft.util.math.Vec3d, float, float, java.lang.String, com.norwood.mcheli.weapon.MCH_WeaponInfo);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;FFLjava/lang/String;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;)V

  public boolean isCooldownCountReloadTime();
    descriptor: ()Z

  public void update(int);
    descriptor: (I)V

  public boolean shot(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  private boolean handleServerShot(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  private boolean handleClientShot(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  public boolean lock(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  public void onUnlock(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)V

  private void updateActiveBullets(net.minecraft.entity.Entity, net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)V
}
Compiled from "MCH_WeaponParam.java"
public class com.norwood.mcheli.weapon.MCH_WeaponParam {
  public net.minecraft.entity.Entity entity;
    descriptor: Lnet/minecraft/entity/Entity;
  public net.minecraft.entity.Entity user;
    descriptor: Lnet/minecraft/entity/Entity;
  public double posX;
    descriptor: D
  public double posY;
    descriptor: D
  public double posZ;
    descriptor: D
  public float rotYaw;
    descriptor: F
  public float rotPitch;
    descriptor: F
  public float rotRoll;
    descriptor: F
  public int option1;
    descriptor: I
  public int option2;
    descriptor: I
  public double targetPosX;
    descriptor: D
  public double targetPosY;
    descriptor: D
  public double targetPosZ;
    descriptor: D
  public boolean hasTargetPosition;
    descriptor: Z
  public boolean requireWarTechPayload;
    descriptor: Z
  public int payloadWeaponIndex;
    descriptor: I
  int firingHardpointSlot;
    descriptor: I
  public boolean payloadLaunchAttempted;
    descriptor: Z
  public boolean automaticDefense;
    descriptor: Z
  public boolean isInfinity;
    descriptor: Z
  public boolean isTurret;
    descriptor: Z
  public boolean result;
    descriptor: Z
  public boolean reload;
    descriptor: Z
  public float minPitch;
    descriptor: F
  public float maxPitch;
    descriptor: F
  public float randYaw;
    descriptor: F
  public float randPitch;
    descriptor: F
  public com.norwood.mcheli.weapon.MCH_WeaponParam();
    descriptor: ()V

  public void setPosAndRot(double, double, double, float, float);
    descriptor: (DDDFF)V

  public void setPosition(double, double, double);
    descriptor: (DDD)V

  public void setRotation(float, float);
    descriptor: (FF)V
}
Compiled from "MCH_WeaponInfo.java"
public class com.norwood.mcheli.weapon.MCH_WeaponInfo extends com.norwood.mcheli.MCH_BaseInfo {
  public static java.util.Random rand;
    descriptor: Ljava/util/Random;
  public final java.lang.String name;
    descriptor: Ljava/lang/String;
  public boolean useHBM;
    descriptor: Z
  public com.norwood.mcheli.weapon.MCH_WeaponInfo$Payload payloadNTM;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponInfo$Payload;
  public boolean effectOnly;
    descriptor: Z
  public com.norwood.mcheli.compat.hbm.VNTSettingContainer vntSettingContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/VNTSettingContainer;
  public com.norwood.mcheli.compat.hbm.ChemicalContainer chemicalContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/ChemicalContainer;
  public com.norwood.mcheli.compat.hbm.MistContainer mistContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/MistContainer;
  public com.norwood.mcheli.compat.hbm.MukeContainer mukeContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/MukeContainer;
  public com.norwood.mcheli.compat.hbm.NTSettingContainer ntSettingContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/NTSettingContainer;
  public com.norwood.mcheli.compat.hbm.FireContainer fireContainer;
    descriptor: Lcom/norwood/mcheli/compat/hbm/FireContainer;
  public java.lang.String explosionType;
    descriptor: Ljava/lang/String;
  public java.lang.String displayName;
    descriptor: Ljava/lang/String;
  public java.lang.String type;
    descriptor: Ljava/lang/String;
  public java.lang.String warTechProfile;
    descriptor: Ljava/lang/String;
  public boolean warTechOnly;
    descriptor: Z
  public com.norwood.mcheli.weapon.MCH_StandaloneStore standaloneStore;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_StandaloneStore;
  public int power;
    descriptor: I
  public float acceleration;
    descriptor: F
  public float accelerationInWater;
    descriptor: F
  public int explosion;
    descriptor: I
  public int explosionBlock;
    descriptor: I
  public float explosionRadius;
    descriptor: F
  public float explosionDamageRadius;
    descriptor: F
  public int explosionInWater;
    descriptor: I
  public int explosionAltitude;
    descriptor: I
  public int delayFuse;
    descriptor: I
  public float bound;
    descriptor: F
  public int timeFuse;
    descriptor: I
  public boolean flaming;
    descriptor: Z
  public com.norwood.mcheli.weapon.MCH_SightType sight;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_SightType;
  public float[] zoom;
    descriptor: [F
  public int delay;
    descriptor: I
  public int reloadTime;
    descriptor: I
  public int round;
    descriptor: I
  public int suppliedNum;
    descriptor: I
  public int maxAmmo;
    descriptor: I
  public java.util.List<com.norwood.mcheli.weapon.MCH_WeaponInfo$RoundItem> roundItems;
    descriptor: Ljava/util/List;
  public int soundDelay;
    descriptor: I
  public float soundVolume;
    descriptor: F
  public float soundPitch;
    descriptor: F
  public float soundPitchRandom;
    descriptor: F
  public int soundPattern;
    descriptor: I
  public int lockTime;
    descriptor: I
  public boolean ridableOnly;
    descriptor: Z
  public float proximityFuseDist;
    descriptor: F
  public int rigidityTime;
    descriptor: I
  public float accuracy;
    descriptor: F
  public int bomblet;
    descriptor: I
  public int bombletSTime;
    descriptor: I
  public float bombletDiff;
    descriptor: F
  public int modeNum;
    descriptor: I
  public int fixMode;
    descriptor: I
  public int piercing;
    descriptor: I
  public int heatCount;
    descriptor: I
  public int maxHeatCount;
    descriptor: I
  public boolean isFAE;
    descriptor: Z
  public boolean isGuidedTorpedo;
    descriptor: Z
  public float gravity;
    descriptor: F
  public float gravityInWater;
    descriptor: F
  public float velocityInWater;
    descriptor: F
  public boolean destruct;
    descriptor: Z
  public java.lang.String trajectoryParticleName;
    descriptor: Ljava/lang/String;
  public int trajectoryParticleStartTick;
    descriptor: I
  public int trajectoryParticleEndTick;
    descriptor: I
  public boolean disableSmoke;
    descriptor: Z
  public com.norwood.mcheli.weapon.MCH_Cartridge cartridge;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_Cartridge;
  public com.norwood.mcheli.MCH_Color color;
    descriptor: Lcom/norwood/mcheli/MCH_Color;
  public com.norwood.mcheli.MCH_Color colorInWater;
    descriptor: Lcom/norwood/mcheli/MCH_Color;
  public float smokeSize;
    descriptor: F
  public int smokeNum;
    descriptor: I
  public int smokeMaxAge;
    descriptor: I
  public java.lang.String dispenseItemLoc;
    descriptor: Ljava/lang/String;
  public net.minecraft.item.Item dispenseItem;
    descriptor: Lnet/minecraft/item/Item;
  public int dispenseDamege;
    descriptor: I
  public int dispenseRange;
    descriptor: I
  public int recoilBufCount;
    descriptor: I
  public int recoilBufCountSpeed;
    descriptor: I
  public float length;
    descriptor: F
  public float radius;
    descriptor: F
  public float angle;
    descriptor: F
  public boolean displayMortarDistance;
    descriptor: Z
  public boolean fixCameraPitch;
    descriptor: Z
  public float cameraRotationSpeedPitch;
    descriptor: F
  public int target;
    descriptor: I
  public int markTime;
    descriptor: I
  public float recoil;
    descriptor: F
  public java.lang.String bulletModelName;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.weapon.MCH_BulletModel bulletModel;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_BulletModel;
  public int bulletModelEndTick;
    descriptor: I
  public java.lang.String bulletModelNameEnd;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.weapon.MCH_BulletModel bulletModelEnd;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_BulletModel;
  public java.lang.String bombletModelName;
    descriptor: Ljava/lang/String;
  public com.norwood.mcheli.weapon.MCH_BulletModel bombletModel;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_BulletModel;
  public com.norwood.mcheli.MCH_DamageFactor damageFactor;
    descriptor: Lcom/norwood/mcheli/MCH_DamageFactor;
  public java.lang.String group;
    descriptor: Ljava/lang/String;
  public java.util.List<com.norwood.mcheli.weapon.MCH_WeaponInfo$MuzzleFlash> listMuzzleFlash;
    descriptor: Ljava/util/List;
  public java.util.List<com.norwood.mcheli.weapon.MCH_WeaponInfo$MuzzleFlash> listMuzzleFlashSmoke;
    descriptor: Ljava/util/List;
  public net.minecraft.util.ResourceLocation fireSound;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation hitSound;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation hitSoundIron;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation railgunSound;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public net.minecraft.util.ResourceLocation weaponSwitchSound;
    descriptor: Lnet/minecraft/util/ResourceLocation;
  public int flakParticlesCrack;
    descriptor: I
  public int numParticlesFlak;
    descriptor: I
  public float flakParticlesDiff;
    descriptor: F
  public boolean isHeatSeekerMissile;
    descriptor: Z
  public boolean isRadarMissile;
    descriptor: Z
  public int maxDegreeOfMissile;
    descriptor: I
  public int initMaxDegreeTick;
    descriptor: I
  public int initMaxDegreeOfMissile;
    descriptor: I
  public int tickEndHoming;
    descriptor: I
  public int maxLockOnRange;
    descriptor: I
  public int maxLockOnAngle;
    descriptor: I
  public float pdHDNMaxDegree;
    descriptor: F
  public int pdHDNMaxDegreeLockOutCount;
    descriptor: I
  public int antiFlareCount;
    descriptor: I
  public int lockMinHeight;
    descriptor: I
  public boolean passiveRadar;
    descriptor: Z
  public boolean semiActiveRadar;
    descriptor: Z
  public int passiveRadarLockOutCount;
    descriptor: I
  public boolean laserGuidance;
    descriptor: Z
  public boolean hasLaserGuidancePod;
    descriptor: Z
  public boolean enableOffAxis;
    descriptor: Z
  public double turningFactor;
    descriptor: D
  public int initTurningFactorTick;
    descriptor: I
  public double initTurningFactor;
    descriptor: D
  public boolean enableChunkLoader;
    descriptor: Z
  public boolean activeRadar;
    descriptor: Z
  public int scanInterval;
    descriptor: I
  public int weaponSwitchCount;
    descriptor: I
  public float recoilPitch;
    descriptor: F
  public float recoilYaw;
    descriptor: F
  public float recoilPitchRange;
    descriptor: F
  public float recoilYawRange;
    descriptor: F
  public float recoilRecoverFactor;
    descriptor: F
  public float speedFactor;
    descriptor: F
  public int speedFactorStartTick;
    descriptor: I
  public int speedFactorEndTick;
    descriptor: I
  public boolean speedDependsAircraft;
    descriptor: Z
  public boolean canLockMissile;
    descriptor: Z
  public boolean canLockInWater;
    descriptor: Z
  public boolean enableBVR;
    descriptor: Z
  public int minRangeBVR;
    descriptor: I
  public boolean predictTargetPos;
    descriptor: Z
  public int numLockedChaffMax;
    descriptor: I
  public float explosionDamageVsLiving;
    descriptor: F
  public float explosionDamageVsPlayer;
    descriptor: F
  public float explosionDamageVsPlane;
    descriptor: F
  public float explosionDamageVsVehicle;
    descriptor: F
  public float explosionDamageVsTank;
    descriptor: F
  public float explosionDamageVsHeli;
    descriptor: F
  public float explosionDamageVsShip;
    descriptor: F
  public boolean explosionThroughWall;
    descriptor: Z
  public float explosionThroughWallFactor;
    descriptor: F
  public boolean isNewExplosionBreak;
    descriptor: Z
  public boolean disableDestroyBlock;
    descriptor: Z
  public boolean canBeIntercepted;
    descriptor: Z
  public int autoDefenseRange;
    descriptor: I
  public boolean canAirburst;
    descriptor: Z
  public int explosionAirburst;
    descriptor: I
  public boolean ccip;
    descriptor: Z
  public java.lang.String ccipTexture;
    descriptor: Ljava/lang/String;
  public float ccipFactor;
    descriptor: F
  public int crossType;
    descriptor: I
  public boolean hasMortarRadar;
    descriptor: Z
  public double mortarRadarMaxDist;
    descriptor: D
  public int markerRocketSpawnNum;
    descriptor: I
  public int markerRocketSpawnDiff;
    descriptor: I
  public int markerRocketSpawnHeight;
    descriptor: I
  public int markerRocketSpawnSpeed;
    descriptor: I
  public int hitSoundRange;
    descriptor: I
  public boolean enableExhaustFlare;
    descriptor: Z
  public boolean spawnBulletInAir;
    descriptor: Z
  public int spawnBulletMaxNum;
    descriptor: I
  public int spawnBulletIntervalTick;
    descriptor: I
  public int spawnBulletPerNum;
    descriptor: I
  public boolean spawnBulletInheritSpeed;
    descriptor: Z
  public boolean destructAfterSpawnBullet;
    descriptor: Z
  public boolean ahead;
    descriptor: Z
  public int aheadSolveIntervalTick;
    descriptor: I
  public java.util.List<com.norwood.mcheli.weapon.MCH_IBulletDecay> bulletDecay;
    descriptor: Ljava/util/List;
  public boolean enableBulletDecay;
    descriptor: Z
  public java.util.List<com.norwood.mcheli.MCH_PotionEffect> potionEffect;
    descriptor: Ljava/util/List;
  public boolean isGPSMissile;
    descriptor: Z
  public boolean ballisticMissile;
    descriptor: Z
  public double ballisticArcFactor;
    descriptor: D
  public double ballisticArcMinHeight;
    descriptor: D
  public double ballisticArcMaxHeight;
    descriptor: D
  public double ballisticMinDistance;
    descriptor: D
  public boolean ballisticLateralSine;
    descriptor: Z
  public double ballisticLateralAmplitude;
    descriptor: D
  public double ballisticLateralWaves;
    descriptor: D
  public double ballisticLateralPhaseDeg;
    descriptor: D
  public double ballisticLateralStartRatio;
    descriptor: D
  public double ballisticLateralEndRatio;
    descriptor: D
  public double ballisticTerminalNoWeaveDist;
    descriptor: D
  public double ballisticTerminalCylinderRadius;
    descriptor: D
  public int canister;
    descriptor: I
  public int canisterType;
    descriptor: I
  public double dragInAir;
    descriptor: D
  public int buckshotCount;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_WeaponInfo$BuckshotPayload buckshotPayload;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponInfo$BuckshotPayload;
  public boolean lockEntity;
    descriptor: Z
  public boolean cameraFollowLockEntity;
    descriptor: Z
  public float cameraFollowStrength;
    descriptor: F
  public boolean antiRadiationMissile;
    descriptor: Z
  public int armEmitterLostGraceTick;
    descriptor: I
  public int armMemoryTimeTick;
    descriptor: I
  public boolean armCruiseEnable;
    descriptor: Z
  public double armCruiseStartDistance;
    descriptor: D
  public double armCruiseTerminalRadius;
    descriptor: D
  public double armCruiseTerminalHeight;
    descriptor: D
  public boolean enableDataLink;
    descriptor: Z
  public boolean onlyDataLink;
    descriptor: Z
  public boolean enableHMS;
    descriptor: Z
  public java.lang.String nameOnRWR;
    descriptor: Ljava/lang/String;
  public float rcsFrontFactor;
    descriptor: F
  public float rcsSideFactor;
    descriptor: F
  public float rcsRearFactor;
    descriptor: F
  public float rcsTimeFactor;
    descriptor: F
  public int proximityFuseTick;
    descriptor: I
  public float proximityFuseDamage;
    descriptor: F
  public int proximityFuseHeight;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_MineFuze mineFuze;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_MineFuze;
  public float mineRange;
    descriptor: F
  public int mineArmDelay;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_WeaponInfo(com.norwood.mcheli.helper.addon.AddonResourceLocation, java.lang.String, java.lang.String);
    descriptor: (Lcom/norwood/mcheli/helper/addon/AddonResourceLocation;Ljava/lang/String;Ljava/lang/String;)V

  public void onPostReload();
    descriptor: ()V

  public void loadNTMFunctionality();
    descriptor: ()V

  public boolean validate();
    descriptor: ()Z

  public float getDamageFactor(net.minecraft.entity.Entity);
    descriptor: (Lnet/minecraft/entity/Entity;)F

  public boolean isMine();
    descriptor: ()Z

  public java.lang.String getWeaponTypeName();
    descriptor: ()Ljava/lang/String;

  public float getRecoilPitch();
    descriptor: ()F

  public float getRecoilYaw();
    descriptor: ()F

  public int getCurrentMaxDegree(int);
    descriptor: (I)I

  public double getCurrentTurningFactor(int);
    descriptor: (I)D

  public static boolean isCCIPSupportedType(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  static {};
    descriptor: ()V

  private static java.lang.String jvmdowngrader$concat$$init$$1(java.lang.String);
    descriptor: (Ljava/lang/String;)Ljava/lang/String;
}
Compiled from "MCH_WeaponSet.java"
public class com.norwood.mcheli.weapon.MCH_WeaponSet {
  private static final java.util.Random rand;
    descriptor: Ljava/util/Random;
  public final com.norwood.mcheli.weapon.MCH_WeaponSet$Recoil[] recoilBuffer;
    descriptor: [Lcom/norwood/mcheli/weapon/MCH_WeaponSet$Recoil;
  protected final com.norwood.mcheli.weapon.MCH_WeaponBase[] weapons;
    descriptor: [Lcom/norwood/mcheli/weapon/MCH_WeaponBase;
  protected final int[] lastUsedCount;
    descriptor: [I
  private final java.lang.String name;
    descriptor: Ljava/lang/String;
  private int currentHeat;
    descriptor: I
  public int cooldownSpeed;
    descriptor: I
  public int cooldown;
    descriptor: I
  public int reloadCooldown;
    descriptor: I
  public int soundWait;
    descriptor: I
  private float rotBarrelSpd;
    descriptor: F
  private float rotBarrel;
    descriptor: F
  private float prevRotBarrel;
    descriptor: F
  protected int ammo;
    descriptor: I
  protected int ammoReserve;
    descriptor: I
  private float yaw;
    descriptor: F
  private float prevYaw;
    descriptor: F
  private float defYaw;
    descriptor: F
  private float turretYaw;
    descriptor: F
  private float pitch;
    descriptor: F
  private float prevPitch;
    descriptor: F
  private int currentWeaponIndex;
    descriptor: I
  private int optionParm1;
    descriptor: I
  private int optionParm2;
    descriptor: I
  public com.norwood.mcheli.weapon.MCH_WeaponSet(com.norwood.mcheli.weapon.MCH_WeaponBase[]);
    descriptor: ([Lcom/norwood/mcheli/weapon/MCH_WeaponBase;)V

  public com.norwood.mcheli.weapon.MCH_WeaponSet(com.norwood.mcheli.weapon.MCH_WeaponBase);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponBase;)V

  public boolean isName(java.lang.String);
    descriptor: (Ljava/lang/String;)Z

  public int getMagSize();
    descriptor: ()I

  public int getRestAllAmmoNum();
    descriptor: ()I

  public void setReserveAmmo(int);
    descriptor: (I)V

  public int getMaxAmmo();
    descriptor: ()I

  public void supplyRestAllAmmo();
    descriptor: ()V

  public boolean isBusy();
    descriptor: ()Z

  public java.lang.String getDisplayName();
    descriptor: ()Ljava/lang/String;

  public boolean canFire();
    descriptor: ()Z

  public boolean hasLongDelay();
    descriptor: ()Z

  public boolean manualReload();
    descriptor: ()Z

  public void reload();
    descriptor: ()V

  public void reloadMag();
    descriptor: ()V

  public void switchMode();
    descriptor: ()V

  public void onSwitchWeapon(boolean, boolean);
    descriptor: (ZZ)V

  private void applySwitchCooldown(int);
    descriptor: (I)V

  public boolean isUsed(int);
    descriptor: (I)Z

  public void update(net.minecraft.entity.Entity, boolean, boolean);
    descriptor: (Lnet/minecraft/entity/Entity;ZZ)V

  private void updateLastUsedCounts();
    descriptor: ()V

  private void updateHeatMechanics(com.norwood.mcheli.weapon.MCH_WeaponInfo);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;)V

  private void updateCooldowns();
    descriptor: ()V

  private void updateBarrelRotation(boolean);
    descriptor: (Z)V

  public void updateWeapon(net.minecraft.entity.Entity, boolean, int);
    descriptor: (Lnet/minecraft/entity/Entity;ZI)V

  private void updateRecoil(com.norwood.mcheli.weapon.MCH_WeaponSet$Recoil, boolean);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet$Recoil;Z)V

  public boolean use(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  public boolean prepareUse(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Z

  private void setFiringHardpoint(com.norwood.mcheli.weapon.MCH_WeaponParam, int);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;I)V

  private void setupWeaponParam(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponBase, com.norwood.mcheli.weapon.MCH_WeaponInfo);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponBase;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;)V

  private void handlePostFire(com.norwood.mcheli.weapon.MCH_WeaponParam, com.norwood.mcheli.weapon.MCH_WeaponBase, com.norwood.mcheli.weapon.MCH_WeaponInfo);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;Lcom/norwood/mcheli/weapon/MCH_WeaponBase;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;)V

  public void waitAndReloadByOther(boolean);
    descriptor: (Z)V

  public com.norwood.mcheli.weapon.MCH_WeaponBase getFirstWeapon();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponBase;

  public com.norwood.mcheli.weapon.MCH_WeaponBase getCurrentWeapon();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponBase;

  public com.norwood.mcheli.weapon.MCH_WeaponBase getWeapon(int);
    descriptor: (I)Lcom/norwood/mcheli/weapon/MCH_WeaponBase;

  public int getWeaponsCount();
    descriptor: ()I

  public com.norwood.mcheli.weapon.MCH_WeaponInfo getInfo();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;

  public double getImpactDistance(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)D

  public net.minecraft.util.math.Vec3d getPredictedImpactPoint(com.norwood.mcheli.weapon.MCH_WeaponParam);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponParam;)Lnet/minecraft/util/math/Vec3d;

  public com.norwood.mcheli.weapon.MCH_WeaponSet$Recoil[] getRecoilBuffer();
    descriptor: ()[Lcom/norwood/mcheli/weapon/MCH_WeaponSet$Recoil;

  public com.norwood.mcheli.weapon.MCH_WeaponBase[] getWeapons();
    descriptor: ()[Lcom/norwood/mcheli/weapon/MCH_WeaponBase;

  public int[] getLastUsedCount();
    descriptor: ()[I

  public java.lang.String getName();
    descriptor: ()Ljava/lang/String;

  public int getCurrentHeat();
    descriptor: ()I

  public int getCooldownSpeed();
    descriptor: ()I

  public int getCooldown();
    descriptor: ()I

  public int getReloadCooldown();
    descriptor: ()I

  public int getSoundWait();
    descriptor: ()I

  public float getRotBarrelSpd();
    descriptor: ()F

  public float getRotBarrel();
    descriptor: ()F

  public float getPrevRotBarrel();
    descriptor: ()F

  public int getAmmo();
    descriptor: ()I

  public int getAmmoReserve();
    descriptor: ()I

  public float getYaw();
    descriptor: ()F

  public float getPrevYaw();
    descriptor: ()F

  public float getDefYaw();
    descriptor: ()F

  public float getTurretYaw();
    descriptor: ()F

  public float getPitch();
    descriptor: ()F

  public float getPrevPitch();
    descriptor: ()F

  public int getCurrentWeaponIndex();
    descriptor: ()I

  public int getOptionParm1();
    descriptor: ()I

  public int getOptionParm2();
    descriptor: ()I

  public void setRotBarrelSpd(float);
    descriptor: (F)V

  public void setRotBarrel(float);
    descriptor: (F)V

  public void setPrevRotBarrel(float);
    descriptor: (F)V

  public void setAmmo(int);
    descriptor: (I)V

  public void setYaw(float);
    descriptor: (F)V

  public void setPrevYaw(float);
    descriptor: (F)V

  public void setDefYaw(float);
    descriptor: (F)V

  public void setTurretYaw(float);
    descriptor: (F)V

  public void setPitch(float);
    descriptor: (F)V

  public void setPrevPitch(float);
    descriptor: (F)V

  static {};
    descriptor: ()V
}


## Verified envelope semantics, continuation 2026-12-09

These facts are from the pinned WarTech dev148 javap bytecode already recorded above. They are not in-world acceptance receipts.

- ModernVehicleProfile constructor maps the first integer after the model name to slots, the next to tier, then scale, prepareTicks, interval and reloadTicks. BUK_M3 has six slots and tier 2; OSA has six slots and tier 1. RADAR_9S18 has zero slots and tier 0. Treat 9S18 as observation-only, rather than inventing a launcher capability.
- EntityModernVehicle.eligible(Entity):boolean calls canInterceptorEngage(target, profile.tier, getDefenseEngagementRange()), compares getThreatTier(target) against the launcher tier, then calls hasDefenseContact with a false strategic-only argument and AirDefenseFireControl.canLaunch. Launch delay is 24 plus ModernLaunchGeometry.capDelay. It explicitly rejects EntityStrategicMissile on this mobile path.
- MissileTrackingService.canInterceptorEngage(Entity,int,double):boolean delegates tier 4 to SiloDefense.eligible. Ordinary tiers require a nonzero target tier below 4 and launcher tiers 1 through 3. HBM artillery shells additionally require launcher tier at most 2 and engagement-range argument at most 220. This method does not establish a universal maximum target speed.
- MissileTrackingService.hasDefenseContact(World,Entity,Vec3d,String,boolean):boolean first checks native linked-radar/command contact. With the final boolean false, the local fallback requires squared distance at most 12100, equivalent to 110 blocks, and AirDefenseVisibility.visible. Presence of this fallback does not prove every platform uses it.
- MissileTrackingService.applyRadarActivationEnvelope(Entity,int):int returns tier 3 or higher contacts only after ticksExisted reaches 50 and target posY is at least 18 blocks above World.getHeight at the target X/Z. This is a target-class activation check, rather than a blanket absolute-Y altitude ceiling for aircraft.
- AirDefenseFireControl.speed(int):double is 8.5 for tier 1, 16.0 for tier 2, and 19.0 for the remaining branch, in native blocks per tick. These are interceptor speeds, not hard-coded maximum target speeds.
- AirDefenseFireControl.canLaunch(Entity,Vec3d,double,int,int):boolean delegates tier 4 to SiloDefense.reachable. Tiers 1 through 3 require positive engagement range and nonnegative launch delay, then use the actual meetingTime solver. WarTech missile remaining flight ticks bound the prediction horizon.
- AirDefenseFireControl.meetingTime(IntFunction<Vec3d>,int,double,double,int):double searches integer ticks after launch delay, rejects nonfinite forecast points, relative forecast Y below -2, points beyond engagement range, and points the interceptor cannot reach at its native speed. Both sides of these boundaries still need native fixture coverage.

Relevant raw evidence is wartech-platform-routes.txt, wartech-contact-bytecode.txt and wartechJar-bytecode.txt under .gradle/layered-air-defense. The Tor/Pantsir, S400 radar and legacy launcher routes still require complete native route/variant acceptance. Do not infer their envelopes from BUK or OSA.

The installed fpvof34 definition and fpvbombaa weapon definition were inspected read-only. The aircraft is a small UAV with one native self-destruct bomb payload, not a native AA missile launcher. MCH_WeaponBomb.shot requires a UAV helicopter with zero passenger seats for self-destruction. Wingman's bomb movement uses its own approach geometry. A CAP enum change alone does not prove airborne interception. The installed ah-6x UAV instead has a native aim92_l AA missile loadout. No aircraft loadout, CAP source behavior or addon definition was changed during this inspection.

## CAP implementation hook verification, 2026-12-09
Re-ran Java 8 javap -p -s against McHeliCE candidate dev JAR before extending the existing Wingman and AA target mixins. Full receipt: .gradle/layered-air-defense/cap-hook-signatures.txt. Existing AA weapon signatures remain in mcheli-aa-signatures.txt. The implementation uses existing resolveTarget/tryFire and isValidAATarget hooks; no guessed native member.


>   private net.minecraft.entity.Entity resolveTarget(net.minecraft.world.WorldServer, net.minecraft.entity.Entity, com.norwood.mcheli.wingman.wingman.WingmanEntry);
      descriptor: (Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;Lcom/norwood/mcheli/wingman/wingman/WingmanEntry;)Lnet/minecraft/entity/Entity;
>   private void tryFire(net.minecraft.entity.Entity, net.minecraft.entity.Entity, net.minecraft.entity.Entity, float, float, java.lang.String);
      descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;FFLjava/lang/String;)V
>   private java.lang.String resolveWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
      descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Ljava/lang/String;
>   private boolean matchesWeaponType(com.norwood.mcheli.weapon.MCH_WeaponSet, java.lang.String);
      descriptor: (Lcom/norwood/mcheli/weapon/MCH_WeaponSet;Ljava/lang/String;)Z
>   public net.minecraft.entity.Entity shootingEntity;
      descriptor: Lnet/minecraft/entity/Entity;
>   public net.minecraft.entity.Entity shootingAircraft;
      descriptor: Lnet/minecraft/entity/Entity;
>   private boolean isValidAATarget(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d, double);
      descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;D)Z
>   private double calculateAngle(net.minecraft.entity.Entity, net.minecraft.util.math.Vec3d);
      descriptor: (Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/Vec3d;)D
>   public static boolean isEntityOnGround(net.minecraft.entity.Entity, int);
      descriptor: (Lnet/minecraft/entity/Entity;I)Z
>   public java.lang.String weaponType;
      descriptor: Ljava/lang/String;



CAP retained guidance: MCH_EntityAAMissile.onUpdate()V verified in cap-missile-signatures.txt. Base bullet public shootingAircraft, shootingEntity and targetEntity Entity fields verified in cap-hook-signatures.txt. Use HEAD injection on existing AA missile mixin to abort only RDP-tagged sorties after authority loss.


>   public void onUpdate();
      descriptor: ()V



Production archive javap -p -s MCH_EntityAAMissile verifies public func_70071_h_()V (SRG). Dev archive verifies public onUpdate()V. The existing mixin uses both exact aliases with remap=false, require=1; Dynamic documents the provider mapping distinction for the annotation processor.


Fixture marker API javap receipt cap-fixture-marker-signatures.txt: McHeliWingman.MARKER_BLOCK (WingmanMarkerBlock), WingmanMarkerTileEntity.setMarkerType(MarkerType)V. Existing marker lifecycle signatures are recorded above. Fixture uses the native marker, never a fabricated tile.

## UAV operator identity, 2026-12-10
MCH_EntityAircraft.getUavStation returns IUavStation, not an Entity. Verified IUavStation.getOperator()Lnet/minecraft/entity/Entity; below before using that method. Do not assume a station is a mounted Entity.

Compiled from "IUavStation.java"
public interface com.norwood.mcheli.uav.IUavStation {
  public abstract net.minecraft.util.math.Vec3d getPos();
    descriptor: ()Lnet/minecraft/util/math/Vec3d;

  public abstract com.norwood.mcheli.aircraft.MCH_EntityAircraft getControlled();
    descriptor: ()Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;

  public abstract void setControlled(com.norwood.mcheli.aircraft.MCH_EntityAircraft);
    descriptor: (Lcom/norwood/mcheli/aircraft/MCH_EntityAircraft;)V

  public abstract com.norwood.mcheli.uav.IUavStation$StationType getType();
    descriptor: ()Lcom/norwood/mcheli/uav/IUavStation$StationType;

  public void setType(com.norwood.mcheli.uav.IUavStation$StationType);
    descriptor: (Lcom/norwood/mcheli/uav/IUavStation$StationType;)V

  public void setUavPosition(double, double, double);
    descriptor: (DDD)V

  public abstract net.minecraft.entity.Entity getOperator();
    descriptor: ()Lnet/minecraft/entity/Entity;
}

## Legacy mobile air-defense route, verified 2026-12-10

Commands: Java 8 `javap -p -s -c -classpath <pinned wartechJar>` for
`LegacyEntityTypes$MobileAirDefense`, `$S400Radar`, `$RadarTruck`,
`$FixedGroundVehicle`, `PoweredAirDefenseTileEntity`,
`LegacyTileTypes$PatriotLauncher`, `$S400Launcher`, `EntityWarTechGroundVehicle`,
`EntityWarTechBase`, and `WarTechEntityProfile`. Raw receipts:
`wartech-legacy-air-platforms.txt`, `wartech-ground-signatures.txt`,
`wartech-ground-bytecode.txt`, `wartech-base-profile-bytecode.txt` under
`.gradle/layered-air-defense/`.

FACT: MobileAirDefense is a FixedGroundVehicle/EntityWarTechGroundVehicle with
WarTechEntityProfile.MOBILE_AIR_DEFENSE, not EntityModernVehicle. WarTechContent's
native MobileAirDefenseSystem deployable uses entity key `mobile_air_defense`
and variants `tor_m1`, `pantsir_s2`. S400Radar uses S400_RADAR on the same legacy
vehicle inheritance branch. RadarTruck uses RADAR_TRUCK. Consequently the existing
EntityModernVehicle eligible mixin does not prove coverage of these legacy vehicles.

FACT: EntityWarTechGroundVehicle.tickShorad()V computes interceptor tier 2 for
isTor() and tier 1 for Pantsir. It calls MissileTrackingService.findLaunchThreat
with current range, launcher key, owner, local=false, launch-delay=36, then
findTrackingThreat for retained contact. It checks native deployed/operational
state, fire mode, animation cap/hold, ammunition slot and cooldown; native
ShoradAnimation.tick drives releaseShorad(Entity)V. The source must preserve
these native limits. Tor has eight launch slots and Pantsir twelve in this
selection path. Native speed/altitude eligibility remains delegated to the
tracking/fire-control methods; do not infer a target speed ceiling from missile
velocity or animation pitch.

FACT: PatriotLauncher and S400Launcher extend TileEntityWarTechMachine and thus
use its existing stationary engageTarget hook. PoweredAirDefenseTileEntity is an
ancestor abstraction, not proof of a separate Patriot launcher class. Legacy
mobile deployment, management and retained-contact runtime acceptance remain open.

## Native seeker UUID consistency, 2026-12-10
Verified before setting the selected server hardpoint's guidance target. MCH_WeaponSet.getCurrentWeapon() returns MCH_WeaponBase (recorded above); WeaponEntitySeeker.guidanceSystem is public final; MCH_WeaponGuidanceSystem.setTarget(Entity)V and clearLock()V are verified in cap-hook-signatures.txt. Set the native seeker as well as option1 because native handleServerShot prefers an existing seeker target over option1.

Compiled from "MCH_WeaponEntitySeeker.java"
public abstract class com.norwood.mcheli.weapon.MCH_WeaponEntitySeeker extends com.norwood.mcheli.weapon.MCH_WeaponBase {
  public final com.norwood.mcheli.weapon.MCH_WeaponGuidanceSystem guidanceSystem;
    descriptor: Lcom/norwood/mcheli/weapon/MCH_WeaponGuidanceSystem;
  public com.norwood.mcheli.weapon.MCH_WeaponEntitySeeker(net.minecraft.world.World, net.minecraft.util.math.Vec3d, float, float, java.lang.String, com.norwood.mcheli.weapon.MCH_WeaponInfo);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/util/math/Vec3d;FFLjava/lang/String;Lcom/norwood/mcheli/weapon/MCH_WeaponInfo;)V

  public com.norwood.mcheli.weapon.MCH_WeaponGuidanceSystem getGuidanceSystem();
    descriptor: ()Lcom/norwood/mcheli/weapon/MCH_WeaponGuidanceSystem;

  public int getLockCount();
    descriptor: ()I

  public int getLockCountMax();
    descriptor: ()I

  public void setLockCountMax(int);
    descriptor: (I)V

  public void setLockChecker(com.norwood.mcheli.weapon.MCH_IEntityLockChecker);
    descriptor: (Lcom/norwood/mcheli/weapon/MCH_IEntityLockChecker;)V

  public void update(int);
    descriptor: (I)V

  public static java.util.List<com.norwood.mcheli.weapon.MCH_EntityBaseBullet> getShootBullets(net.minecraft.world.World, net.minecraft.entity.Entity, double);
    descriptor: (Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;D)Ljava/util/List;
}

## CustomNPC crew disabled state, 2026-12-10
Java 8 javap -p -s against pinned customNpcsJar, noppes.npcs.entity.data.DataAI. Full receipt customnpc-crew-ai-signatures.txt. Direct field check added only after verifying public aiDisabled:Z.


>   public boolean aiDisabled;
      descriptor: Z
>   public boolean isAIDisabled();
      descriptor: ()Z
>   public void setIsAIDisabled(boolean);
      descriptor: (Z)V



## Exact HBM ABM structure, read-only template evidence 2026-12-10

Active Lab `structures/active/rduc_balistic_interceptor_01.rcst` SHA-256:
DB005C904F2717F5BF73CA5994D13C92B93152843B8126DE6EB33BE25B7D32E1.
Read the ZIP structure.json and parsed worldData.nbt using the existing local
NBT reader. Raw local receipts: interceptor-worldData.nbt,
interceptor-template.json and read-template-nbt.cjs under the evidence directory.
The template is rotatable/mirrorable and naturally generated with a limit of 14
per dimension. Block collection width=26 (X), height=15 (Y), length=16 (Z).

Native tiles and offsets: launch pad `hbm:tileentity_launch_pad` [21,4,12],
radar `hbm:tileentity_machine_radar_nt` [3,5,5], battery
`hbm:tileentity_machine_battery` [3,4,2]. Pad inventory slot 0 contains exactly
one `hbm:missile_anti_ballistic`; slot 2 contains a charged battery pack. Radar
scanMissiles=1, scanShells=0, scanPlayers=0, power=0 in the template; it must
obtain native power before readiness passes. No native NPC entities are stored
in this template. The RDP mapping claims this exact structure for RDUC without
injecting ammunition, power or crew. Live crew and explicit arming remain
required. This is template evidence, not a placement or interception receipt.

## HBM native aircraft-target extension, verified 2026-12-10

`javap -p -s` against pinned hbmJar for `com.hbm.util.CompatExternal`:
public static registerTurretTargetingCondition(Class,BiFunction):void,
descriptor (Ljava/lang/Class;Ljava/util/function/BiFunction;)V.
Public static turretTargetCondition has descriptor Ljava/util/HashMap; and generic
value BiFunction<Entity,Object,Integer>. Exact receipt:
hbm-native-target-extension-signatures.txt.

Native TileEntityTurretBaseNT.entityAcceptableTarget(Entity)Z bytecode checks
universal blacklist first, then these conditional callbacks. Return -1 denies,
1 admits, and 0 continues native policy. seekNewTarget scans Entity.class,
not only living mobs. Native targetMachines handling follows the callback.
The managed callback explicitly honors targetMachines and prior callback denial,
and returns the original decision for ordinary turrets. Native aiming, range,
line-of-sight and firing remain in HBM. No global simple-class whitelist is used.

Fixture-only active-world ticket: javap -p -s against actual Forge 14.23.5.2847 universal JAR, receipt forge-fixture-chunk-signatures.txt. Verified setForcedChunkLoadingCallback(Object,LoadingCallback)V; requestTicket(Object,amu,Type)Ticket; forceChunk(Ticket,amn)V; releaseTicket(Ticket)V. amu/amn are the production Minecraft World/ChunkPos types mapped by the pinned ForgeGradle 2847 MCP build. Tickets belong only to the disposable fixture mod and are released at completion; production loaders are unchanged.
