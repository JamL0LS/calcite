use calcite_java::uuid::uuid_to_string;

use super::pair::Pair;
use super::services::{PREMIUM, profile_id};

const MISSING: &str = "00000000-0000-0000-0000-000000000005";

pub fn compare(pair: &mut Pair) -> Vec<String> {
    let premium = uuid_to_string(profile_id(PREMIUM));
    let lines = [
        format!("fetchprofile id {premium}"),
        format!("fetchprofile id {premium}"),
        format!("fetchprofile id {MISSING}"),
        format!("fetchprofile name {PREMIUM}"),
        format!("fetchprofile name {PREMIUM}"),
        "fetchprofile name Ghost".to_owned(),
        "fetchprofile name has space".to_owned(),
        "fetchprofile id not-a-uuid".to_owned(),
    ];
    for line in &lines {
        pair.run_console_answered(&[line]);
    }
    Vec::new()
}
