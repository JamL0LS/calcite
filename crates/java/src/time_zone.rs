use std::sync::LazyLock;

use jiff::tz::{TimeZone, TimeZoneDatabase};
use jiff::{Timestamp, Zoned};

static RULES: LazyLock<TimeZoneDatabase> = LazyLock::new(TimeZoneDatabase::bundled);
static DEFAULT: LazyLock<TimeZone> = LazyLock::new(|| {
    let system = TimeZone::system();
    system.iana_name().and_then(zone).unwrap_or(system)
});

pub fn zone(id: &str) -> Option<TimeZone> {
    RULES.get(id).ok()
}

pub fn default_zone() -> TimeZone {
    DEFAULT.clone()
}

pub fn now() -> Zoned {
    Timestamp::now().to_zoned(default_zone())
}
