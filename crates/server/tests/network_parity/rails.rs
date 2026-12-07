use std::net::SocketAddr;

use super::commands::run;
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scenarios;

const SETUP: &[&str] = &["gamerule random_tick_speed 0", "gamerule block_drops false"];

const TRACKS: &[&str] = &[
    "setblock 64 -60 76 rail",
    "setblock 65 -60 76 rail",
    "setblock 64 -60 77 rail",
    "setblock 63 -60 76 rail",
    "setblock 66 -60 76 stone",
    "setblock 66 -59 76 rail",
    "setblock 67 -59 76 rail",
    "setblock 66 -60 76 air",
    "setblock 64 -60 78 rail",
    "setblock 64 -60 77 air",
    "setblock 70 -60 77 rail",
    "setblock 69 -60 78 rail",
    "setblock 71 -60 78 rail",
    "setblock 70 -60 78 rail",
    "setblock 70 -60 79 rail",
    "setblock 70 -59 78 redstone_block",
    "setblock 70 -59 78 air",
    "setblock 70 -61 78 air",
];

const POWERED: &[&str] = &[
    "fill 64 -60 82 74 -60 82 powered_rail[shape=east_west]",
    "setblock 63 -60 82 redstone_block",
    "setblock 63 -60 82 air",
    "setblock 69 -59 82 redstone_block",
    "setblock 75 -60 82 stone",
    "setblock 75 -59 82 powered_rail",
    "setblock 69 -59 82 air",
    "fill 64 -60 84 68 -60 84 activator_rail[shape=east_west]",
    "setblock 66 -60 85 lever[face=floor,powered=true]",
    "setblock 66 -60 85 air",
];

const DETECTORS: &[&str] = &[
    "setblock 64 -60 88 detector_rail[powered=true]",
    "setblock 65 -60 88 rail",
    "setblock 66 -60 88 detector_rail",
    "setblock 66 -60 89 detector_rail[powered=true] strict",
    "setblock 66 -60 90 rail",
    "fill 64 -60 92 66 -60 92 rail[waterlogged=true]",
];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scenarios((vanilla, None), (ours, None), "rails", &[(OPERATOR, lay)])
}

fn lay(session: &mut Session) {
    session.transcript.confirm_teleports = true;
    run(session, SETUP);
    run(session, TRACKS);
    run(session, POWERED);
    run(session, DETECTORS);
}
