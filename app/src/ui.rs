use dioxus::prelude::*;
use redus_editor_core::Document;

const STARTER: &str = "fn main() {\n    println!(\"Hello from Redus!\");\n}\n";

#[derive(Clone, Copy, PartialEq)]
struct FileTab {
    name: &'static str,
    language: &'static str,
    content: &'static str,
}

const FILES: [FileTab; 3] = [
    FileTab { name: "main.rs", language: "Rust", content: STARTER },
    FileTab { name: "lib.rs", language: "Rust", content: "pub fn greet(name: &str) -> String {\n    format!(\"Hello, {name}!\")\n}\n" },
    FileTab { name: "README.md", language: "Markdown", content: "# My project\n\nStart writing something great.\n" },
];

#[component]
pub fn App() -> Element {
    let mut active_file = use_signal(|| 0usize);
    let mut buffer = use_signal(|| STARTER.to_string());
    let mut explorer_open = use_signal(|| true);
    let mut search_open = use_signal(|| false);
    let mut search_query = use_signal(String::new);
    let mut saved = use_signal(|| true);

    let active = FILES[active_file()];
    let document = Document::new(buffer());
    let line_count = document.line_count();
    let match_count = document.find(&search_query(), false).len();

    rsx! {
        document::Link { rel: "stylesheet", href: asset!("/assets/main.css") }
        main { class: "app-shell",
            header { class: "topbar",
                div { class: "brand-mark", "R" }
                div { class: "brand-copy",
                    strong { "redus" }
                    span { "CODE WORKSPACE" }
                }
                div { class: "topbar-spacer" }
                button { class: "icon-button", title: "Toggle explorer", onclick: move |_| explorer_open.set(!explorer_open()), "☷" }
                button { class: "icon-button", title: "Find in file", onclick: move |_| search_open.set(!search_open()), "⌕" }
                button { class: "save-button", disabled: true, title: "File persistence is not implemented yet", "Save" }
            }
            section { class: "workspace",
                if explorer_open() {
                    aside { class: "explorer",
                        div { class: "panel-heading", "EXPLORER" }
                        div { class: "project-name", "▾  MY PROJECT" }
                        for (index, file) in FILES.iter().enumerate() {
                            button {
                                class: if active_file() == index { "file-row active" } else { "file-row" },
                                onclick: move |_| {
                                    active_file.set(index);
                                    buffer.set(FILES[index].content.to_string());
                                    saved.set(true);
                                },
                                span { class: "file-glyph", "◇" }
                                span { "{file.name}" }
                            }
                        }
                        div { class: "explorer-hint", "Your workspace\nwill appear here." }
                    }
                }
                section { class: "editor-column",
                    nav { class: "tabs",
                        for (index, file) in FILES.iter().enumerate() {
                            button {
                                class: if active_file() == index { "tab active" } else { "tab" },
                                onclick: move |_| {
                                    active_file.set(index);
                                    buffer.set(FILES[index].content.to_string());
                                    saved.set(true);
                                },
                                span { class: "tab-dot" }
                                "{file.name}"
                                if active_file() == index && !saved() { span { class: "dirty-dot", "•" } }
                            }
                        }
                    }
                    if search_open() {
                        div { class: "search-bar",
                            span { "⌕" }
                            input {
                                placeholder: "Find in file",
                                value: "{search_query}",
                                oninput: move |event| search_query.set(event.value())
                            }
                            span { class: "search-count", "{match_count} matches" }
                            button { class: "icon-button small", onclick: move |_| search_open.set(false), "×" }
                        }
                    }
                    div { class: "breadcrumb", "workspace  /  {active.name}" }
                    div { class: "editor",
                        div { class: "line-numbers",
                            for line in 1..=line_count.min(300) { div { "{line}" } }
                        }
                        textarea {
                            class: "code-input",
                            spellcheck: "false",
                            autocapitalize: "off",
                            autocomplete: "off",
                            autocorrect: "off",
                            value: "{buffer}",
                            oninput: move |event| {
                                buffer.set(event.value());
                                saved.set(false);
                            }
                        }
                    }
                    footer { class: "statusbar",
                        span { "●  {active.language}" }
                        span { "{line_count} lines" }
                        span { if saved() { "Sample file" } else { "Unsaved draft" } }
                    }
                }
            }
            nav { class: "bottom-nav",
                button { class: "bottom-item active", span { "⌘" } small { "Editor" } }
                button { class: "bottom-item", onclick: move |_| explorer_open.set(!explorer_open()), span { "▤" } small { "Files" } }
                button { class: "bottom-item", onclick: move |_| search_open.set(!search_open()), span { "⌕" } small { "Search" } }
                button { class: "bottom-item", span { "⚙" } small { "Settings" } }
            }
        }
    }
}
