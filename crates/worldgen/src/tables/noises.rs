use calcite_registries::value::Value;

use crate::definition::{NoiseDef, Normalization};
use crate::tables::leak;

pub fn noise_def(name: &'static str, value: &Value) -> NoiseDef {
    NoiseDef {
        name,
        first_octave: value.at(1).int(),
        base_amplitude: value.at(0).double(),
        octave_count: value.at(2).int(),
        normalize: normalization(value.at(3)),
        amplitudes: leak::slice(value.at(4).items().iter().map(Value::double).collect()),
    }
}

fn normalization(value: &Value) -> Normalization {
    match value {
        Value::First(enabled) if enabled.boolean() => Normalization::Enabled,
        Value::First(_) => Normalization::Disabled,
        _ => Normalization::Legacy,
    }
}
