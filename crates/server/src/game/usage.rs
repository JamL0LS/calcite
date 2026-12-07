use std::time::Instant;

use crate::usage_stats::Snapshot;

impl super::Game {
    pub(super) fn report_usage(&mut self) {
        let now = Instant::now();
        if !self.usage.as_ref().is_some_and(|usage| usage.due(now)) {
            return;
        }
        let snapshot = Snapshot {
            players: self.in_game().count(),
            entities: self.entities.iter().map(|level| level.all().count()).sum(),
            tick_nanos: self.tick_times.average(self.tick_count),
        };
        if let Some(usage) = self.usage.as_mut() {
            usage.send(now, snapshot);
        }
    }
}
