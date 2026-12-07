use std::net::SocketAddr;

use super::commands;
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scattered_scenarios;
use super::spawned::type_id;
use super::waits::STEP;

const ROLL_TICKS: u64 = 20;
const READ: &[&str] = &["Pos", "Motion", "Rotation", "FlippedRotation", "OnGround"];

const SETUP: &[&str] = &[
    "gamerule random_tick_speed 0",
    "gamerule max_minecart_speed",
    "tp @s 0.5 -60 12.5 180 0",
    "tick freeze",
    "fill 0 -60 0 14 -60 0 minecraft:rail[shape=east_west]",
    "setblock -1 -60 -4 minecraft:stone",
    "setblock 0 -61 -4 minecraft:redstone_block",
    "fill 0 -60 -4 3 -60 -4 minecraft:powered_rail[shape=east_west]",
    "fill 4 -60 -4 14 -60 -4 minecraft:rail[shape=east_west]",
    "fill 0 -61 -8 3 -61 -8 minecraft:stone",
    "setblock 0 -61 -8 minecraft:rail[shape=east_west]",
    "setblock 1 -61 -8 minecraft:rail[shape=ascending_east]",
    "fill 2 -60 -8 6 -60 -8 minecraft:rail[shape=east_west]",
    "setblock 0 -60 4 minecraft:rail[shape=east_west]",
    "setblock 1 -60 4 minecraft:rail[shape=south_west]",
    "fill 1 -60 5 1 -60 9 minecraft:rail[shape=north_south]",
    "fill 0 -60 -12 14 -60 -12 minecraft:rail[shape=east_west]",
];

const SHOWN_CART: &str = r#"summon minecraft:chest_minecart 0.5 -60 -11.5 {Motion:[0.3d,0d,0d],UUID:[I;6,6,6,9],Tags:["rolled"]}"#;

const CARTS: &[&str] = &[
    r#"summon minecraft:minecart 0.5 -60 0.5 {Motion:[0.6d,0d,0d],UUID:[I;6,6,6,1],Tags:["rolled"]}"#,
    r#"summon minecraft:minecart 1.5 -60 -3.5 {UUID:[I;6,6,6,2],Tags:["rolled"]}"#,
    r#"summon minecraft:minecart -0.5 -61 -7.5 {Motion:[0.5d,0d,0d],UUID:[I;6,6,6,3],Tags:["rolled"]}"#,
    r#"summon minecraft:minecart 0.5 -60 4.5 {Motion:[0.4d,0d,0d],UUID:[I;6,6,6,4],Tags:["rolled"]}"#,
];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scattered_scenarios((vanilla, None), (ours, None), "new_minecarts", &[(OPERATOR, carts)])
}

fn run(session: &mut Session, command: &str) {
    commands::run(session, &[command]);
}

fn carts(session: &mut Session) {
    session.transcript.confirm_teleports = true;
    session.transcript.hidden_mover_kinds.push(type_id("minecraft:minecart"));
    for command in SETUP {
        run(session, command);
    }
    for cart in CARTS {
        commands::synced_command(session, cart, STEP);
    }
    commands::step_ticks_on_sync(session, session.transcript.time_syncs + 1, ROLL_TICKS);
    commands::synced_command(session, SHOWN_CART, STEP);
    commands::step_ticks_on_sync(session, session.transcript.time_syncs + 1, ROLL_TICKS);
    let shown = session.transcript.spawned.iter().rev().find(|(_, kind)| *kind == type_id("minecraft:chest_minecart")).map(|(id, _)| *id).expect("the chest minecart was summoned");
    session.transcript.hidden_movers.push(shown);
    for index in (1..=CARTS.len()).chain([9]) {
        for key in READ {
            run(session, &format!(r#"tellraw @s {{"nbt":"{key}","entity":"@e[nbt={{UUID:[I;6,6,6,{index}]}},limit=1]"}}"#));
        }
    }
    run(session, "kill @e[tag=rolled]");
    run(session, "tick unfreeze");
}
