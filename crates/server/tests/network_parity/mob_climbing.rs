use std::net::SocketAddr;
use std::time::Duration;

use super::commands::{self, command_in_phase, step_ticks_in_phase, synced_command};
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scattered_scenarios;

pub const GROUP: &str = "mob-climbing";
const SETTLE: Duration = Duration::from_millis(1500);

const FIELD: &[&str] = &[
    "gamerule random_tick_speed 0",
    "gamerule mob_drops false",
    "gamerule advance_time false",
    "time set midnight",
    "tp @s 20.5 -60 8.5 -90 0",
    "gamemode creative",
    "fill 30 -60 -1 30 -54 1 minecraft:stone",
    "fill 40 -63 0 42 -61 2 minecraft:water",
    "setblock 23 -60 0 minecraft:water",
    "tick freeze",
];
const SINKER: &str = r#"summon zombie 41.5 -61 1.5 {UUID:[I;7,7,14,1],Silent:1b,PersistenceRequired:1b,Tags:["sinker"],active_effects:[{id:"minecraft:slow_falling",duration:2000,show_particles:0b}],attributes:[{id:"minecraft:movement_speed",base:0.0d},{id:"minecraft:jump_strength",base:0.0d}]}"#;
const SINK_TICKS: u64 = 40;
const SUNK: &[&str] = &["data get entity @e[tag=sinker,limit=1] Pos"];
const CLIMBER: &str = r#"summon spider 29.3 -60 0.5 {UUID:[I;7,7,14,2],Silent:1b,PersistenceRequired:1b,Tags:["climber"],attributes:[{id:"minecraft:movement_speed",base:0.0d},{id:"minecraft:jump_strength",base:0.0d}]}"#;
const CLIMB_TICKS: u64 = 30;
const CLIMBED: &[&str] = &["data get entity @e[tag=climber,limit=1] Pos"];
const GONE: &[&str] = &["kill @e[tag=sinker]", "kill @e[tag=climber]"];
const DYING_TICKS: u64 = 25;

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scattered_scenarios((vanilla, None), (ours, None), GROUP, &[(OPERATOR, climb)])
}

fn climb(session: &mut Session) {
    session.transcript.confirm_teleports = true;
    commands::run(session, FIELD);
    let summoned = synced_command(session, SINKER, SETTLE);
    step_ticks_in_phase(session, summoned, SINK_TICKS);
    commands::run(session, SUNK);
    command_in_phase(session, summoned, CLIMBER, SETTLE);
    step_ticks_in_phase(session, summoned, CLIMB_TICKS);
    commands::run(session, CLIMBED);
    session.transcript.hide_system_chat = true;
    commands::run(session, GONE);
    step_ticks_in_phase(session, summoned, DYING_TICKS);
    commands::run(session, &["tick unfreeze"]);
}
