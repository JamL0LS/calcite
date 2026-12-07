use std::net::SocketAddr;

use super::commands::run;
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scenarios;

pub const GROUP: &str = "forceload-now";

const LOADED: &[&str] = &[
    "forceload add 800 800",
    "setblock 800 -60 800 stone",
    "execute if block 800 -60 800 stone",
    "execute in minecraft:the_end run forceload add 496 496 520 520",
    "execute in minecraft:the_end run setblock 512 100 512 glass",
    "execute in minecraft:the_end if block 512 100 512 glass",
    "forceload remove all",
    "execute in minecraft:the_end run forceload remove all",
];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scenarios((vanilla, None), (ours, None), GROUP, &[(OPERATOR, load)])
}

fn load(session: &mut Session) {
    run(session, LOADED);
}
