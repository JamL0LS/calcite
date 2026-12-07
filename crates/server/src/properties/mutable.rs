use super::ServerProperties;
use crate::server_pack::server_pack;

const SERVER_THREAD: &str = "Server thread";

const MIN_BROADCAST_PERCENTAGE: i32 = 10;
const MAX_BROADCAST_PERCENTAGE: i32 = 1000;

impl ServerProperties {
    fn update(&mut self, key: &str, value: String) {
        server_pack(&self.pack_settings, SERVER_THREAD);
        self.stored.update(key, value);
    }

    fn update_choice(&mut self, key: &str, index: u8) {
        server_pack(&self.pack_settings, SERVER_THREAD);
        self.stored.update_choice(key, index);
    }

    pub fn set_player_idle_timeout(&mut self, minutes: i32) {
        self.player_idle_timeout = minutes;
        self.update("player-idle-timeout", minutes.to_string());
    }

    pub fn set_white_list(&mut self, white_list: bool) {
        self.white_list = white_list;
        self.update("white-list", white_list.to_string());
    }

    pub fn set_enforce_whitelist(&mut self, enforce: bool) {
        self.enforce_whitelist = enforce;
        self.update("enforce-whitelist", enforce.to_string());
    }

    pub fn set_allow_flight(&mut self, allow: bool) {
        self.allow_flight = allow;
        self.update("allow-flight", allow.to_string());
    }

    pub fn set_motd(&mut self, motd: &str) {
        motd.clone_into(&mut self.motd);
        self.update("motd", motd.to_owned());
    }

    pub fn set_force_game_mode(&mut self, force: bool) {
        self.force_game_mode = force;
        self.update("force-gamemode", force.to_string());
    }

    pub fn set_difficulty(&mut self, difficulty: u8) {
        self.difficulty = difficulty;
        self.update_choice("difficulty", difficulty);
    }

    pub fn set_game_mode(&mut self, game_mode: u8) {
        self.game_mode = game_mode;
        self.update_choice("gamemode", game_mode);
    }

    pub fn set_spawn_protection(&mut self, radius: i32) {
        self.spawn_protection = radius;
        self.update("spawn-protection", radius.to_string());
    }

    pub fn set_op_permission_level(&mut self, level: u8) {
        self.op_permission_level = level;
        self.update("op-permission-level", level.to_string());
    }

    pub fn set_view_distance(&mut self, distance: i32) {
        self.view_distance = distance;
        self.update("view-distance", distance.to_string());
    }

    pub fn set_simulation_distance(&mut self, distance: i32) {
        self.simulation_distance = distance;
        self.update("simulation-distance", distance.to_string());
    }

    pub fn set_max_players(&mut self, max: i32) {
        self.max_players = max;
        self.update("max-players", max.to_string());
    }

    pub fn set_enable_status(&mut self, enable: bool) {
        self.enable_status = enable;
        self.update("enable-status", enable.to_string());
    }

    pub fn set_hide_online_players(&mut self, hide: bool) {
        self.hide_online_players = hide;
        self.update("hide-online-players", hide.to_string());
    }

    pub fn set_entity_broadcast_range_percentage(&mut self, percentage: i32) {
        let percentage = percentage.clamp(MIN_BROADCAST_PERCENTAGE, MAX_BROADCAST_PERCENTAGE);
        self.entity_broadcast_range_percentage = percentage;
        self.update("entity-broadcast-range-percentage", percentage.to_string());
    }

    pub fn set_status_heartbeat_interval(&mut self, seconds: i32) {
        self.status_heartbeat_interval = seconds;
        self.update("status-heartbeat-interval", seconds.to_string());
    }

    pub fn set_pause_when_empty_seconds(&mut self, seconds: i32) {
        self.pause_when_empty_seconds = seconds;
        self.update("pause-when-empty-seconds", seconds.to_string());
    }

    pub fn set_accepts_transfers(&mut self, accept: bool) {
        self.accepts_transfers = accept;
        self.update("accepts-transfers", accept.to_string());
    }
}
