use super::super::Game;
use super::headless::Headless;
use super::identity::{IdentityHashes, hash_map_order};
use super::info::{GameTestInfo, InfoId};
use super::reporter::Reporter;
use super::runner::Runner;

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
enum State {
    #[default]
    Idle,
    Running,
    Halting,
}

#[derive(Default)]
pub struct GameTests {
    pub infos: Vec<GameTestInfo>,
    pub ticking: Vec<InfoId>,
    pub runner: Option<Runner>,
    failed: Vec<(i32, String)>,
    pub identities: IdentityHashes,
    state: State,
    pub reporter: Reporter,
    pub headless: Option<Headless>,
}

impl GameTests {
    pub fn add(&mut self, info: GameTestInfo) -> InfoId {
        self.infos.push(info);
        self.infos.len() - 1
    }

    pub fn remember_failed(&mut self, id: &str) {
        if !self.failed.iter().any(|(_, known)| known == id) {
            let hash = self.identities.test(id);
            self.failed.push((hash, id.to_owned()));
        }
    }

    pub fn forget_failed(&mut self) {
        self.failed.clear();
    }

    pub fn failed(&self) -> Vec<String> {
        hash_map_order(self.failed.clone())
    }
}

impl Game {
    pub(in crate::game) fn clear_game_tests(&mut self) {
        if self.game_tests.state != State::Idle {
            self.game_tests.state = State::Halting;
            return;
        }
        self.game_tests.ticking.clear();
        if self.game_tests.runner.is_some() {
            self.stop_runner();
            self.game_tests.runner = None;
            self.game_tests.infos.clear();
        }
    }

    pub(in crate::game) fn tick_game_tests(&mut self) {
        if self.game_tests.runner.is_none() {
            return;
        }
        self.game_tests.state = State::Running;
        for id in self.game_tests.ticking.clone() {
            self.tick_test(id);
            self.send_level_events(self.game_tests.infos[id].level);
        }
        let infos = &self.game_tests.infos;
        self.game_tests.ticking.retain(|&id| !infos[id].done);
        let finishing = self.game_tests.state;
        self.game_tests.state = State::Idle;
        if finishing == State::Halting {
            self.clear_game_tests();
        }
    }
}
