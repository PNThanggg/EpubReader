#[derive(thiserror::Error, Debug)]
pub enum EpubError {
    #[error("not a zip file")]
    NotZip,
    #[error("missing META-INF/container.xml")]
    MissingContainer,
    #[error("no rootfile in container.xml")]
    NoRootfile,
    #[error("missing OPF {0}")]
    MissingOpf(String),
    #[error("empty spine")]
    EmptySpine,
    #[error(transparent)]
    Io(#[from] std::io::Error),
}
