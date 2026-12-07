pub mod arguments;
pub mod context;
pub mod dispatcher;
pub mod error;
mod hash_order;
pub mod reader;
pub mod suggestion;
pub mod tree;
pub mod usage;

pub use context::{Context, ContextBuilder, ContextChain, ParsedArgument, ParsedNode, StringRange};
pub use dispatcher::{Family, ParseResults, parse, parse_error};
pub use error::{BuiltIn, ErrorContext, SyntaxError, SyntaxFields};
pub use reader::StringReader;
pub use suggestion::{Suggestion, SuggestionContext, Suggestions, SuggestionsBuilder};
pub use tree::{Flags, Kind, Node, NodeId, ROOT, Tree};
