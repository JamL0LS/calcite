use std::sync::atomic::{AtomicU64, Ordering};

const INITIAL_RANGE: f64 = 16.0;

pub struct SensorRange(AtomicU64);

impl Default for SensorRange {
    fn default() -> SensorRange {
        SensorRange(AtomicU64::new(INITIAL_RANGE.to_bits()))
    }
}

impl SensorRange {
    pub fn get(&self) -> f64 {
        f64::from_bits(self.0.load(Ordering::Relaxed))
    }

    pub fn set(&self, range: f64) {
        self.0.store(range.to_bits(), Ordering::Relaxed);
    }
}
