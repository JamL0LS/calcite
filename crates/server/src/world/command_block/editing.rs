use std::sync::LazyLock;

use calcite_data::{Block, BlockState};

use super::super::Level;
use super::super::blocks::{Pos, UPDATE_CLIENTS, named};
use super::super::interaction::{facing, with, with_bool};
use super::{CHAIN, COMMAND_BLOCK, CONDITIONAL, DELAY, Mode, REPEATING, mode};

const FACING: &str = "facing";

static IMPULSE_BLOCK: LazyLock<Block> = LazyLock::new(|| named(COMMAND_BLOCK));
static REPEATING_BLOCK: LazyLock<Block> = LazyLock::new(|| named(REPEATING));
static CHAIN_BLOCK: LazyLock<Block> = LazyLock::new(|| named(CHAIN));

pub struct CommandEdit {
    pub command: String,
    pub mode: i32,
    pub track_output: bool,
    pub conditional: bool,
    pub automatic: bool,
}

fn edited_mode(ordinal: i32) -> Mode {
    match ordinal {
        0 => Mode::Sequence,
        1 => Mode::Auto,
        _ => Mode::Redstone,
    }
}

fn mode_block(mode: Mode) -> Block {
    match mode {
        Mode::Sequence => *CHAIN_BLOCK,
        Mode::Auto => *REPEATING_BLOCK,
        Mode::Redstone => *IMPULSE_BLOCK,
    }
}

impl Level {
    pub fn edit_command_block(&mut self, pos: Pos, edit: CommandEdit, enabled: bool) -> bool {
        if self.command_block(pos).is_none() {
            return false;
        }
        let current = self.block(pos);
        let old_mode = mode(current);
        let new_mode = edited_mode(edit.mode);
        let state = edited_state(current, new_mode, edit.conditional);
        if state != current {
            self.replace_command_block_state(pos, state);
        }
        if let Some(command) = self.command_block_mut(pos) {
            command.base.command = edit.command;
            command.base.success_count = 0;
            command.base.track_output = edit.track_output;
            if !edit.track_output {
                command.base.last_output = None;
            }
        }
        self.set_command_automatic(pos, state, edit.automatic);
        if old_mode != new_mode {
            self.command_mode_switched(pos, state);
        }
        if enabled {
            self.block_entity_changed(pos);
            self.block_updated(pos);
        }
        true
    }

    fn replace_command_block_state(&mut self, pos: Pos, state: BlockState) {
        let Some(entity) = self.block_entity(pos).cloned() else {
            return;
        };
        self.set_block(pos, state, UPDATE_CLIENTS);
        self.set_block_entity(entity);
    }

    fn command_mode_switched(&mut self, pos: Pos, state: BlockState) {
        let Some(command) = self.command_block(pos) else {
            return;
        };
        if mode(state) == Mode::Auto && (command.powered || command.auto) {
            self.mark_condition_met(pos);
            self.schedule_tick(pos, state.block(), DELAY);
        }
    }
}

fn edited_state(current: BlockState, mode: Mode, conditional: bool) -> BlockState {
    let base = mode_block(mode).default_state();
    let facing = facing(current).map_or("north", |direction| direction.name());
    with_bool(with(base, FACING, facing), CONDITIONAL, conditional)
}
