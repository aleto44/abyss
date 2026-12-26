package com.example.abyss.play;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import com.example.abyss.life.Senses;
import com.example.abyss.life.Stranger;
import com.example.abyss.life.Weapon;
import com.example.abyss.mob.Attack;
import com.example.abyss.mob.Quarry;
import com.example.abyss.world.air.Day;

/** Another delver as what lives below knows them: it sees, hears, smells and hunts them as it does the player, and they are hurt by it. */
final class Hunted implements Quarry {

    /** What a step of an injury takes off somebody who has health and not parts. */
    private static final float STEP = 24;

    private final Play play;
    private final Other who;
    private final Stranger self;
    private double fast;
    private double wasX = Double.NaN;
    private double wasZ;

    Hunted(Play play, Other who, Stranger self) {
        this.play = play;
        this.who = who;
        this.self = self;
    }

    void tick(float dt) {
        Person p = self.person();
        if (!Double.isNaN(wasX)) {
            fast += (Math.hypot(p.x() - wasX, p.z() - wasZ) / dt - fast) * 0.2;
        }
        wasX = p.x();
        wasZ = p.z();
    }

    @Override
    public double x() {
        return self.person().x();
    }

    @Override
    public double y() {
        return self.person().y();
    }

    @Override
    public double z() {
        return self.person().z();
    }

    @Override
    public double height() {
        return who.softly() || who.scout.behind() ? 1.3 : 1.8;
    }

    @Override
    public double yaw() {
        return self.person().yaw();
    }

    @Override
    public double pitch() {
        return 0;
    }

    @Override
    public double speed() {
        return fast;
    }

    @Override
    public boolean there() {
        return !self.person().dead() && !self.person().out();
    }

    @Override
    public boolean hidden() {
        return who.craft.hidden();
    }

    @Override
    public boolean quiet() {
        return false;
    }

    @Override
    public float lit() {
        return play.prey == null ? 1 : play.prey.lit(self.person().x(), self.person().y(), self.person().z());
    }

    @Override
    public float glare() {
        return who.lamp() ? Senses.shows(Numbers.lights(Kind.LAMP), Day.light(play.air.now())) : 0;
    }

    @Override
    public boolean covered() {
        return self.person().weapon() == Kind.SPEAR;
    }

    @Override
    public Way way() {
        return who.way();
    }

    @Override
    public boolean leavesTrail() {
        return true;
    }

    @Override
    public float struck(Attack a, float how, double fromX, double fromZ, float push) {
        Person p = self.person();
        if (!there()) {
            return 0;
        }
        double dx = p.x() - fromX;
        double dz = p.z() - fromZ;
        double d = Math.max(0.1, Math.hypot(dx, dz));
        play.blade.strewn.drips(p.x(), p.y() + (a.high() ? 1.3 : 0.6), p.z(), (float) (dx / d), 0.3f, (float) (dz / d), a.big() ? 9 : 5, 2);
        play.heard(com.example.abyss.sound.Sound.STRIKE, p.x(), p.y() + 1.2, p.z(), 0.7f, 0.85f);
        Foe by = who.beastAt(fromX, fromZ);
        play.town.folk.strike(by, p, STEP * a.steps() * how, dx / d, dz / d);
        if (push > 5 && a.big()) {
            play.town.folk.flings(by, p, (float) (dx / d * push * 0.8), Math.min(5, push * 0.4f), (float) (dz / d * push * 0.8));
        } else if (push > 1) {
            play.town.folk.drags(by, p, (float) (dx / d * push), (float) (dz / d * push));
        }
        return Numbers.QUILLS_HARM * self.grown(Kind.QUILLS);
    }

    @Override
    public Ward wards(Attack a, double fromX, double fromY, double fromZ) {
        Person p = self.person();
        if (!there() || p.weapon() == null || !self.fights() || !self.able() || !faces(fromX, fromZ) || Weapon.of(p.weapon()).reach < 2.2f) {
            return null;
        }
        // The longer somebody has been down there, the more often what they hold is where the teeth are.
        return Math.random() < (play.town.folk.wards(p) ? 0.95 : 0.12 + 0.1 * who.who.rank()) ? new Ward(p.weapon(), false, play.blade.strewn) : null;
    }

    @Override
    public double braces(Attack a, double fromX, double fromZ) {
        Person p = self.person();
        return there() && self.fights() && self.able() && a.big() && p.weapon() == Kind.SPEAR && faces(fromX, fromZ) ? Weapon.SPEAR.reach - 0.6 : 0;
    }

    private boolean faces(double x, double z) {
        Person p = self.person();
        return Math.abs(Math.IEEEremainder(Math.atan2(z - p.z(), x - p.x()) - p.yaw(), 2 * Math.PI)) < 0.9;
    }

    @Override
    public void hauled(float vx, float vy, float vz, float firm) {
        if (there()) {
            play.town.folk.drags(null, self.person(), vx, vz);
        }
    }

    @Override
    public Item snuffed() {
        return who.unlit() ? new Item(Kind.LAMP) : null;
    }

    @Override
    public void dimmed(int wings) {
    }

    @Override
    public void meets(Creature c, boolean does) {
    }

    @Override
    public void notes(String words) {
    }
}
