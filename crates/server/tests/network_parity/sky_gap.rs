use std::net::SocketAddr;
use std::time::Duration;

use super::commands::run;
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scenarios;
use super::waits::STEP;

pub const GROUP: &str = "sky-gap";
const SAVE_COOLDOWN: Duration = Duration::from_secs(12);

const PLACED: &[&str] = &[
    "gamerule random_tick_speed 0",
    "setblock 132 -1 84 minecraft:stone",
    "setblock 132 0 84 minecraft:tripwire",
    "setblock 136 0 4 minecraft:tripwire",
    "setblock 40 -1 40 minecraft:stone",
    "setblock 40 0 40 minecraft:light_weighted_pressure_plate",
    "setblock 0 -1 0 minecraft:obsidian",
    "setblock 0 0 0 minecraft:tripwire",
    "execute in minecraft:the_end run forceload add 500 500",
    "execute in minecraft:the_end run setblock 500 16 500 minecraft:tripwire",
];

const REMOVED: &[&str] = &[
    "setblock 132 0 84 minecraft:air",
    "setblock 132 -1 84 minecraft:air",
    "setblock 136 0 4 minecraft:air",
    "setblock 40 0 40 minecraft:air",
    "setblock 40 -1 40 minecraft:air",
    "setblock 0 0 0 minecraft:air",
    "setblock 0 -1 0 minecraft:air",
    "execute in minecraft:the_end run setblock 500 16 500 minecraft:air",
];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scenarios((vanilla, None), (ours, None), GROUP, &[(OPERATOR, gap)])
}

fn gap(session: &mut Session) {
    session.step("lets the save cooldowns pass", &[], SAVE_COOLDOWN);
    run(session, PLACED);
    session.step("waits with the blocks placed", &[], STEP);
    run(session, REMOVED);
    session.step("waits with the blocks removed", &[], STEP);
}
