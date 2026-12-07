use crate::json::Json;

pub fn float(json: &Json) -> f32 {
    match json {
        Json::Number(text) => text
            .parse()
            .unwrap_or_else(|_| panic!("{text} is not a number")),
        _ => panic!("expected a number"),
    }
}
