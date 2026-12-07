use std::sync::{Arc, OnceLock};
use std::thread::{self, Thread};

#[derive(Clone, Default)]
pub struct Wake(Arc<OnceLock<Thread>>);

impl Wake {
    pub fn bind_current(&self) {
        let _ = self.0.set(thread::current());
    }

    pub fn wake(&self) {
        if let Some(thread) = self.0.get() {
            thread.unpark();
        }
    }
}
