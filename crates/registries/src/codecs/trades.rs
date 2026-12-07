use calcite_java::json::JsonElement;
use calcite_nbt::Tag;

use crate::decode::Decoding;
use crate::schema::{Custom, Schema};
use crate::value::Value;
use calcite_codec::DataResult;

pub struct RawJson;

impl Custom for RawJson {
    fn decode<'a>(&self, _: &Decoding, input: &'a JsonElement) -> DataResult<'a, Value> {
        DataResult::Success(Value::String(input.to_string()))
    }

    fn encode(&self, value: &Value) -> Tag {
        Tag::String(value.text().to_owned())
    }
}

pub static VILLAGER_TRADE: Schema = Schema::Custom(&RawJson);
pub static TRADE_SET: Schema = Schema::Custom(&RawJson);
