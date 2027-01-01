package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.features.modules.combat.Aura;

import java.util.function.Consumer;

import static thunder.hack.core.manager.client.ModuleManager.aura;

final class AuraAudit {
    static void run(ClientGameTestContext test, Consumer<String> command) {
        command.accept("difficulty normal");
        command.accept("gamemode survival @a");
        command.accept("fill -6 190 -6 6 190 6 stone");
        command.accept("tp @a 0.5 191 0.5 0 0");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with stick");
        command.accept("item replace entity @a hotbar.5 with diamond_axe");
        command.accept("summon husk 0.5 191 3.48 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        command.accept("fill -1 191 2 1 193 2 stone");
        test.waitTicks(25);
        var mob = test.computeOnClient(mc -> mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(4)).getFirst());
        try {
            test.runOnClient(mc -> {
                mc.player.getInventory().setSelectedSlot(0);
                aura.onlyAngry.setValue(false);
                aura.Mobs.setValue(false);
                aura.hostiles.setValue(true);
                aura.wallRange.setValue(0f);
                aura.onlyWeapon.setValue(true);
                aura.switchMode.setValue(Aura.Switch.Silent);
                aura.enable();
            });
            test.waitTicks(24);
            test.runOnClient(mc -> {
                if (Aura.target != null || mob.getHealth() != 20) throw new AssertionError("Aura wall check target=" + Aura.target + " hp=" + mob.getHealth());
            });
            command.accept("fill -1 191 2 1 193 2 air");
            command.accept("tp @e[type=husk,distance=..3,sort=nearest,limit=1,x=0,y=191,z=3] 1.4 191 2.8");
            for (int i = 0; i < 36 && test.computeOnClient(mc -> mob.getHealth() == 20); i++) test.waitTick();
            test.runOnClient(mc -> {
                if (mob.getHealth() > 13 || !mc.player.getMainHandItem().is(Items.STICK))
                    throw new AssertionError("Aura axe damage or restore failed, hp=" + mob.getHealth() + " target=" + Aura.target);
            });
            command.accept("tp @e[type=husk,x=1,y=191,z=3,distance=..4] 0.5 191 5.5");
            command.accept("summon husk -1.5 191 0.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
            test.waitTicks(5);
            test.runOnClient(mc -> {
                if (!(Aura.target instanceof Husk) || Aura.target == mob) throw new AssertionError("Aura stale lock");
            });
        } finally {
            test.runOnClient(mc -> aura.disable());
        }
    }
}
