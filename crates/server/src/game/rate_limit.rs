use super::{Game, translatable};
use crate::messages::{ConnectionId, EXCEEDED_RATE};

const TICKS_PER_SECOND: u32 = 20;

#[derive(Default)]
pub struct PacketRate {
    ticks: u32,
}

impl Game {
    pub(super) fn tick_rate_limit(&mut self, id: ConnectionId) {
        let limit = self.shared.properties.rate_limit;
        let Some(peer) = self.peers.get_mut(&id) else {
            return;
        };
        let ticks = peer.rate.ticks;
        peer.rate.ticks += 1;
        if !ticks.is_multiple_of(TICKS_PER_SECOND) || peer.closing.is_some() {
            return;
        }
        if peer.link.over_rate_limit(limit) {
            self.disconnect(id, translatable(EXCEEDED_RATE));
        }
    }
}
