use std::net::SocketAddr;

use calcite_protocol::play::{self, PlayerAction};

use super::party::{Party, compare_parties};
use super::sight::{STRIDER, WATCHER, moving, short_view};

const ANY_ENTITY: i32 = 0;
const GROUND: f64 = -60.0;
const LANE_Z: f64 = 0.5;
const STRIDER_X: f64 = 3.5;
const WATCHER_X: f64 = 0.5;
const WALK: f64 = 0.8;
const AMBLE: f64 = 0.7;
const WALKS: u32 = 5;
const RUN: f64 = 1.1;
const RUNS: u32 = 3;
const JUMP_ARC: [(f64, bool); 3] = [(0.42, false), (1.0, false), (0.0, true)];
const JUMP_STRIDE: f64 = 0.5;

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_parties((vanilla, None), (ours, None), "steps", walk)
}

fn walk(party: &mut Party<'_>) {
    party.join(WATCHER);
    party.step(WATCHER, "shortens view", &[short_view()]);
    party.join(STRIDER);
    party.step(STRIDER, "shortens view", &[short_view()]);
    party.step(
        STRIDER,
        "stops flying",
        &[play::player_abilities_request(false)],
    );
    party.step(
        STRIDER,
        "lands",
        &moving(Some([STRIDER_X, GROUND, LANE_Z]), None, true),
    );
    let x = stroll(party, STRIDER, STRIDER_X, WALK, WALKS);
    party.step(
        STRIDER,
        "starts sprinting",
        &[play::player_command(
            ANY_ENTITY,
            PlayerAction::StartSprinting,
        )],
    );
    let x = stroll(party, STRIDER, x, RUN, RUNS);
    jump(party, STRIDER, x);
    party.step(
        STRIDER,
        "stops sprinting",
        &[play::player_command(
            ANY_ENTITY,
            PlayerAction::StopSprinting,
        )],
    );
    let x = stroll(party, WATCHER, WATCHER_X, AMBLE, WALKS);
    jump(party, WATCHER, x);
    party.leave(STRIDER);
}

fn stroll(party: &mut Party<'_>, walker: &str, mut x: f64, stride: f64, strides: u32) -> f64 {
    for _ in 0..strides {
        x += stride;
        party.step(
            walker,
            &format!("walks to {x}"),
            &moving(Some([x, GROUND, LANE_Z]), None, true),
        );
    }
    x
}

fn jump(party: &mut Party<'_>, jumper: &str, mut x: f64) {
    let mut arc = Vec::new();
    for (rise, on_ground) in JUMP_ARC {
        x += JUMP_STRIDE;
        arc.extend(moving(Some([x, GROUND + rise, LANE_Z]), None, on_ground));
    }
    party.step(jumper, &format!("jumps to {x}"), &arc);
}
