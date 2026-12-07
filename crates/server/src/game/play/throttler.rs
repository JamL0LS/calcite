const STEP: i32 = 20;
const TICKS_PER_SECOND: i32 = 20;

#[derive(Default)]
pub struct Throttler {
    count: i32,
}

impl Throttler {
    pub fn increment(&mut self) {
        self.count = self.count.wrapping_add(STEP);
    }

    pub fn tick(&mut self) {
        if self.count > 0 {
            self.count -= 1;
        }
    }

    pub fn under_threshold(&self, seconds: i32) -> bool {
        let threshold = TICKS_PER_SECOND.wrapping_mul(seconds);
        threshold <= 0 || self.count < threshold
    }
}
