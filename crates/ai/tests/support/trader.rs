use calcite_ai::TraderView;

use super::world::World;

impl TraderView for World {
    fn trading_player(&self) -> Option<i32> {
        self.hunt.trading
    }

    fn stop_trading(&mut self) {
        self.hunt.trading = None;
    }

    fn hurt_recently(&self) -> bool {
        self.hunt.hurt_recently
    }
}
