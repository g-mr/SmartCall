"""Provider namespace; implementations live in adapter packages."""


def is_cosyvoice_model(model: str) -> bool:
    return model.strip().lower().startswith("cosyvoice-")


def is_cosyvoice_model(model: str) -> bool:
    return model.strip().lower().startswith("cosyvoice-")
