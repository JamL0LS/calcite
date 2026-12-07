use std::net::SocketAddr;

use super::commands::{run, step_ticks_on_sync};
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scenarios;

pub const GROUP: &str = "growth";
const GROWING_TICKS: u64 = 200;
const SETTLE_SAVES: &str = "fill -16 -64 -16 31 -64 31 minecraft:stone replace minecraft:bedrock";

const SETUP: &[&str] = &[
    "gamerule random_tick_speed 0",
    "weather rain",
    "fill -96 -61 -96 111 -61 7 coarse_dirt replace grass_block",
    "fill -96 -61 8 111 -61 111 coarse_dirt replace grass_block",
    "fill 0 -61 0 6 -61 6 farmland[moisture=7]",
    "setblock 0 -60 0 wheat",
    "setblock 2 -60 0 wheat[age=3]",
    "setblock 4 -60 0 wheat",
    "setblock 6 -60 0 wheat[age=6]",
    "setblock 0 -60 2 carrots",
    "setblock 2 -60 2 carrots[age=5]",
    "setblock 4 -60 2 carrots",
    "setblock 6 -60 2 carrots",
    "setblock 0 -60 4 beetroots",
    "setblock 2 -60 4 beetroots[age=1]",
    "setblock 4 -60 4 beetroots",
    "setblock 6 -60 4 beetroots[age=2]",
    "setblock 0 -60 6 potatoes",
    "setblock 2 -60 6 potatoes[age=2]",
    "setblock 4 -60 6 potatoes",
    "setblock 6 -60 6 potatoes[age=4]",
    "setblock 12 -60 0 sweet_berry_bush",
    "setblock 14 -60 0 sweet_berry_bush[age=2]",
    "setblock 9 -60 5 jungle_log",
    "setblock 9 -59 5 jungle_log",
    "setblock 10 -60 5 cocoa[facing=west]",
    "setblock 8 -59 5 cocoa[facing=east,age=1]",
    "fill 11 -61 3 17 -61 9 stone",
    "fill 12 -61 4 16 -61 8 grass_block",
    "fill 13 -60 5 15 -60 7 stone",
    "fill -2 -61 7 4 -61 13 stone",
    "fill -1 -61 8 3 -61 12 grass_block",
    "fill 0 -61 9 2 -61 11 dirt",
    "setblock 1 -60 10 torch",
];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scenarios((vanilla, None), (ours, None), GROUP, &[(OPERATOR, grow)])
}

fn grow(session: &mut Session) {
    session.transcript.confirm_teleports = true;
    run(session, SETUP);
    run(session, &["tick freeze", "gamerule random_tick_speed 1024"]);
    step_ticks_on_sync(session, session.transcript.time_syncs + 1, GROWING_TICKS);
    run(session, &["gamerule random_tick_speed 0", SETTLE_SAVES]);
}
