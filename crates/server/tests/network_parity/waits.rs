use std::time::Duration;

pub const STEP: Duration = Duration::from_millis(400);
pub const RESPONSE: Duration = Duration::from_secs(5);
pub const KICK: Duration = Duration::from_millis(800);
pub const JOIN: Duration = Duration::from_millis(1000);
pub const LOGIN_LIMIT: Duration = Duration::from_secs(30);
pub const CHUNK_SAVE_INTERVAL: Duration = Duration::from_millis(11_000);
pub const SCHEDULED: Duration = Duration::from_secs(10);
pub const POLL: Duration = Duration::from_millis(20);
pub const AWAIT_LIMIT: Duration = Duration::from_secs(30);
pub const STEP_LIMIT: Duration = Duration::from_secs(120);
