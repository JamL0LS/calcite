use super::World;

impl World {
    pub fn reading_loaded<T>(&mut self, level: usize, mut read: impl FnMut(&World) -> T) -> T {
        loop {
            self.levels[level].chunk_reads.record();
            let result = read(self);
            let Some(chunk) = self.levels[level].chunk_reads.first_miss() else {
                self.levels[level].chunk_reads.forget_attempts();
                return result;
            };
            self.load_full_now(level, &[chunk]);
        }
    }
}
