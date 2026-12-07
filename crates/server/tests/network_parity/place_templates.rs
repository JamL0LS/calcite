use std::net::SocketAddr;
use std::time::Duration;

use super::commands::{run, suggest};
use super::join::Session;
use super::players::OPERATOR;
use super::scenario::compare_scenarios;

pub const GROUP: &str = "place-templates";
const LIGHT_SETTLES: Duration = Duration::from_secs(2);

const PLACES: &[&str] = &[
    "gamerule random_tick_speed 0",
    "tick freeze",
    "fill -8 -58 -8 8 -50 8 stone",
    "place feature regtest:bones 0 -60 0",
    "place feature regtest:bones 40 -60 40",
    "place feature regtest:well 20 -60 -20",
    "place feature regtest:well_turned -20 -60 20",
    "place feature regtest:well_smooth -20 -60 -20",
    "place feature regtest:cube 30 -60 0",
    "place feature regtest:missing 0 -60 30",
    "tick unfreeze",
];
const SUGGESTIONS: &[&str] = &["/place feature regtest:"];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_scenarios((vanilla, None), (ours, None), GROUP, &[(OPERATOR, place)])
}

fn place(session: &mut Session) {
    run(session, PLACES);
    suggest(session, SUGGESTIONS);
    session.step("lets the light settle", &[], LIGHT_SETTLES);
}
