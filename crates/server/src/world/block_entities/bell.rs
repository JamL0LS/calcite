#[derive(Clone, Debug, Default, PartialEq)]
pub struct Bell {
    pub last_ring: i64,
    pub ticks: i32,
    pub shaking: bool,
    pub nearby: Option<Vec<i32>>,
    pub resonating: bool,
    pub resonation_ticks: i32,
}
