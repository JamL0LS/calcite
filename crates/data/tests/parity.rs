use calcite_data::{Block, BlockState, registry};
use calcite_parity::{compare_lines, run_java};

fn all_states() -> impl Iterator<Item = BlockState> {
    (0..=u16::MAX).map_while(BlockState::from_id)
}

#[test]
fn block_states_match_vanilla() {
    let mut ours = vec![format!("states {}", all_states().count())];
    for state in all_states() {
        let block = state.block();
        let described: Vec<String> = block
            .properties()
            .map(|property| {
                let value = state.value(property).expect("block has its own property");
                format!("{}={}", property.name(), property.values()[value])
            })
            .collect();
        let is_default = u8::from(state == block.default_state());
        ours.push(format!(
            "state {} {}[{}] default={is_default}",
            state.id(),
            block.name(),
            described.join(",")
        ));
        for property in block.properties() {
            let next = (state.value(property).expect("own property") + 1) % property.values().len();
            let cycled = state.with(property, next).expect("value in range");
            ours.push(format!(
                "cycle {} {} {}",
                state.id(),
                property.name(),
                cycled.id()
            ));
        }
    }
    let vanilla = run_java(
        env!("CARGO_MANIFEST_DIR"),
        "tests/BlockParity.java",
        &[],
        &[],
    );
    compare_lines(&vanilla, &ours);
}

#[test]
fn states_rebuild_from_their_names() {
    for state in all_states() {
        let block = Block::from_name(state.block().name()).expect("every block is found by name");
        let rebuilt = block
            .properties()
            .fold(block.default_state(), |current, property| {
                let value = property.values()[state.value(property).expect("own property")];
                current
                    .with_named(property.name(), value)
                    .expect("own property value")
            });
        assert_eq!(rebuilt, state);
    }
}

#[test]
fn registries_look_up_both_ways() {
    let items = registry("minecraft:item").expect("item registry exists");
    assert_eq!(items.default, Some("minecraft:air"));
    for (id, name) in items.entries.iter().enumerate() {
        assert_eq!(items.id_of(name), Some(id));
        assert_eq!(items.name_of(id), Some(*name));
    }
    assert_eq!(items.id_of("minecraft:not_an_item"), None);
    assert_eq!(calcite_data::packets::handshake::serverbound::INTENTION, 0);
}
