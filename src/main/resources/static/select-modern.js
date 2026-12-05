const selectStates = new WeakMap();
const nativeSelectValue = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value");
let selectSequence = 0;
let openSelectState = null;

function enhanceSelect(selectEl) {
  if (!(selectEl instanceof HTMLSelectElement) || selectEl.multiple || selectStates.has(selectEl) || !selectEl.parentNode) return;

  const widget = document.createElement("div");
  const nativeSource = document.createElement("span");
  const error = document.createElement("span");
  const labels = Array.from(selectEl.labels || []);
  const labelState = labels.map(label => ({
    label,
    htmlFor: label.htmlFor,
    id: label.id
  }));
  const original = {
    ariaHidden: selectEl.getAttribute("aria-hidden"),
    role: selectEl.getAttribute("role"),
    tabIndex: selectEl.getAttribute("tabindex"),
    hasHiddenClass: selectEl.classList.contains("select-native-hidden"),
    value: Object.getOwnPropertyDescriptor(selectEl, "value")
  };
  const id = ++selectSequence;
  const state = {
    select: selectEl,
    widget,
    nativeSource,
    error,
    labels,
    labelState,
    original,
    mode: null,
    trigger: null,
    value: null,
    panel: null,
    radioButtons: [],
    activeIndex: -1,
    observer: null,
    form: selectEl.form,
    syncQueued: false,
    validationAttempted: false
  };
  selectStates.set(selectEl, state);

  widget.className = "select-widget";
  nativeSource.className = "select-native-source";
  nativeSource.setAttribute("aria-hidden", "true");
  selectEl.setAttribute("aria-hidden", "true");
  error.className = "select-validation-message";
  error.id = `select-error-${id}`;
  error.hidden = true;
  error.setAttribute("role", "alert");
  error.setAttribute("aria-live", "polite");

  const parent = selectEl.parentNode;
  parent.insertBefore(widget, selectEl);
  widget.append(nativeSource);
  nativeSource.append(selectEl);
  selectEl.classList.add("select-native-hidden");
  selectEl.tabIndex = -1;
  selectEl.setAttribute("aria-hidden", "true");
  selectEl.setAttribute("role", "presentation");

  const labelIds = labels.map(label => {
    if (!label.id) label.id = `select-label-${++selectSequence}`;
    return label.id;
  });
  const controlId = `select-control-${id}`;
  labelState.forEach(({label}) => { label.htmlFor = controlId; });

  state.close = restoreFocus => {
    if (state.panel) {
      state.panel.hidden = true;
      state.widget.classList.remove("is-open", "opens-up");
      state.trigger.setAttribute("aria-expanded", "false");
      state.trigger.removeAttribute("aria-activedescendant");
      state.panel.classList.remove("opens-up");
      if (state.panel.parentNode !== state.widget) {
        state.widget.insertBefore(state.panel, state.error);
      }
    }
    if (openSelectState === state) openSelectState = null;
    if (restoreFocus && state.trigger) state.trigger.focus();
  };

  state.scheduleSync = () => {
    if (state.syncQueued) return;
    state.syncQueued = true;
    queueMicrotask(() => {
      state.syncQueued = false;
      if (selectStates.has(selectEl)) state.sync();
    });
  };

  state.setActive = index => {
    const buttons = state.panel ? Array.from(state.panel.querySelectorAll('[role="option"]:not(:disabled)')) : [];
    if (!buttons.length) {
      state.activeIndex = -1;
      state.trigger.removeAttribute("aria-activedescendant");
      return;
    }
    const optionIndex = Number.isInteger(index) ? index : -1;
    const target = buttons.find(button => Number(button.dataset.optionIndex) === optionIndex) || buttons[0];
    state.activeIndex = Number(target.dataset.optionIndex);
    state.panel.querySelectorAll('[role="option"]').forEach(button => button.classList.remove("is-active"));
    target.classList.add("is-active");
    state.trigger.setAttribute("aria-activedescendant", target.id);
    target.scrollIntoView({block: "nearest"});
  };

  state.positionPanel = () => {
    if (!state.panel || state.panel.hidden) return;
    const triggerRect = state.trigger.getBoundingClientRect();
    const margin = 12;
    const spaceBelow = window.innerHeight - triggerRect.bottom;
    const spaceAbove = triggerRect.top;
    const availableWidth = Math.max(120, window.innerWidth - margin * 2);
    const labelWidth = Array.from(state.panel.querySelectorAll(".select-option-label"))
      .reduce((width, label) => Math.max(width, label.scrollWidth), 0);
    const minWidth = Math.min(Math.max(triggerRect.width, 120), availableWidth);
    const panelWidth = Math.min(Math.max(minWidth, labelWidth + 64), availableWidth);
    state.panel.style.setProperty("--select-trigger-width", `${triggerRect.width}px`);
    state.panel.style.minWidth = `${minWidth}px`;
    state.panel.style.width = `${panelWidth}px`;
    state.panel.style.maxWidth = `${availableWidth}px`;
    state.panel.style.left = `${margin}px`;
    state.panel.style.top = `${margin}px`;
    const panelRect = state.panel.getBoundingClientRect();
    const panelHeight = panelRect.height;
    const opensUp = spaceBelow < panelHeight + margin && spaceAbove > spaceBelow;
    const top = opensUp
      ? Math.max(margin, triggerRect.top - panelHeight - 6)
      : Math.min(window.innerHeight - panelHeight - margin, triggerRect.bottom + 6);
    const left = Math.max(
      margin,
      Math.min(triggerRect.left, window.innerWidth - panelRect.width - margin)
    );
    state.widget.classList.toggle("opens-up", opensUp);
    state.panel.classList.toggle("opens-up", opensUp);
    state.panel.style.left = `${left}px`;
    state.panel.style.top = `${top}px`;
  };

  state.open = () => {
    if (!state.trigger || state.trigger.disabled) return;
    if (openSelectState && openSelectState !== state) openSelectState.close(false);
    state.panel.hidden = false;
    document.body.append(state.panel);
    state.widget.classList.add("is-open");
    state.trigger.setAttribute("aria-expanded", "true");
    openSelectState = state;
    const selected = Array.from(selectEl.options).findIndex(option => option.selected && !isOptionDisabled(option));
    state.setActive(selected);
    state.positionPanel();
  };

  state.choose = index => {
    const option = selectEl.options[index];
    if (!option || isOptionDisabled(option) || selectEl.matches(":disabled")) return;
    selectEl.value = option.value;
    if (selectEl.selectedIndex !== index && selectEl.options[index].value === option.value) {
      selectEl.selectedIndex = index;
    }
    selectEl.dispatchEvent(new Event("change", {bubbles: true}));
    if (state.mode === "dropdown") {
      state.close(false);
      state.trigger.focus();
    }
    state.sync();
  };

  state.buildDropdown = () => {
    const trigger = document.createElement("button");
    trigger.id = controlId;
    trigger.type = "button";
    trigger.className = "select-trigger";
    trigger.setAttribute("role", "combobox");
    trigger.setAttribute("aria-haspopup", "listbox");
    trigger.setAttribute("aria-expanded", "false");
    trigger.setAttribute("aria-controls", `select-list-${id}`);

    const value = document.createElement("span");
    value.className = "select-value";
    const chevron = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    chevron.classList.add("select-chevron");
    chevron.setAttribute("viewBox", "0 0 24 24");
    chevron.setAttribute("aria-hidden", "true");
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute("d", "m6 9 6 6 6-6");
    chevron.append(path);
    trigger.append(value, chevron);

    const panel = document.createElement("div");
    panel.id = `select-list-${id}`;
    panel.className = "select-panel";
    if (selectEl.closest(".tanggal-dropdown")) panel.classList.add("select-panel-date");
    if (selectEl.closest(".kalender-kepala")) panel.classList.add("select-panel-calendar");
    panel.setAttribute("role", "listbox");
    panel.hidden = true;

    const labelledBy = labelIds.join(" ");
    if (labelledBy) {
      trigger.setAttribute("aria-labelledby", labelledBy);
      panel.setAttribute("aria-labelledby", labelledBy);
    } else if (selectEl.getAttribute("aria-label")) {
      trigger.setAttribute("aria-label", selectEl.getAttribute("aria-label"));
      panel.setAttribute("aria-label", selectEl.getAttribute("aria-label"));
    }

    trigger.setAttribute("aria-describedby", error.id);
    trigger.addEventListener("click", () => state.panel.hidden ? state.open() : state.close(false));
    trigger.addEventListener("keydown", handleDropdownKeydown);

    state.trigger = trigger;
    state.value = value;
    state.panel = panel;
    state.widget.classList.remove("is-segmented");
    state.widget.classList.add("is-dropdown");
    state.widget.removeAttribute("role");
    state.widget.removeAttribute("aria-labelledby");
    state.widget.removeAttribute("aria-label");
    state.widget.replaceChildren(nativeSource, trigger, panel, error);
  };

  state.buildSegmented = () => {
    const group = document.createElement("div");
    group.id = controlId;
    group.className = "select-segmented";
    group.setAttribute("role", "radiogroup");
    if (labelIds.length) group.setAttribute("aria-labelledby", labelIds.join(" "));
    else if (selectEl.getAttribute("aria-label")) group.setAttribute("aria-label", selectEl.getAttribute("aria-label"));
    group.setAttribute("aria-describedby", error.id);

    state.radioButtons = Array.from(selectEl.options, (option, index) => {
      const radio = document.createElement("button");
      radio.id = `${controlId}-option-${index}`;
      radio.type = "button";
      radio.className = "select-segment";
      radio.setAttribute("role", "radio");
      radio.setAttribute("aria-label", option.label || option.textContent);
      radio.dataset.optionIndex = String(index);
      radio.addEventListener("click", () => {
        state.choose(index);
        radio.focus();
      });
      radio.addEventListener("keydown", event => {
        const direction = event.key === "ArrowRight" || event.key === "ArrowDown" ? 1
          : event.key === "ArrowLeft" || event.key === "ArrowUp" ? -1 : 0;
        if (direction) {
          event.preventDefault();
          const next = state.radioButtons[(index + direction + state.radioButtons.length) % state.radioButtons.length];
          next.focus();
          next.click();
        } else if (event.key === " " || event.key === "Enter") {
          event.preventDefault();
          radio.click();
        }
      });
      return radio;
    });
    state.widget.classList.remove("is-dropdown", "is-open", "opens-up");
    state.widget.classList.add("is-segmented");
    state.widget.removeAttribute("role");
    state.widget.removeAttribute("aria-labelledby");
    state.widget.removeAttribute("aria-label");
    state.widget.replaceChildren(nativeSource, group, error);
    state.radioButtons.forEach(radio => group.append(radio));
    state.trigger = group;
    state.value = null;
    state.panel = null;
  };

  state.sync = () => {
    const options = Array.from(selectEl.options);
    const segmented = isYesNoSelect(selectEl);
    const mode = segmented ? "segmented" : "dropdown";
    if (state.mode !== mode) {
      state.close(false);
      state.mode = mode;
      if (segmented) state.buildSegmented();
      else state.buildDropdown();
    }

    const disabled = selectEl.matches(":disabled");
    const selected = Array.from(selectEl.options).find(option => option.selected) || null;
    const invalid = state.validationAttempted && !selectEl.validity.valid;
    error.hidden = !invalid;
    error.textContent = invalid ? selectValidationMessage(selectEl, state.labels[0]) : "";
    state.widget.classList.toggle("has-error", invalid);
    state.trigger.setAttribute("aria-required", String(selectEl.required));
    state.trigger.setAttribute("aria-invalid", String(invalid));
    if (disabled) state.trigger.setAttribute("aria-disabled", "true");
    else state.trigger.removeAttribute("aria-disabled");

    if (state.mode === "segmented") {
      state.radioButtons.forEach((radio, index) => {
        const option = options[index];
        radio.textContent = option ? (option.label || option.textContent) : "";
        radio.setAttribute("aria-label", option ? (option.label || option.textContent) : "");
        radio.disabled = disabled || isOptionDisabled(option);
        radio.setAttribute("aria-checked", String(Boolean(option && option.selected)));
        radio.tabIndex = option && option.selected ? 0 : -1;
        radio.classList.toggle("is-selected", Boolean(option && option.selected));
      });
      const selectedButton = state.radioButtons.find((_, index) => options[index] && options[index].selected);
      labelState.forEach(({label}) => { label.htmlFor = selectedButton ? selectedButton.id : controlId; });
      return;
    }

    const text = selected ? (selected.label || selected.textContent) : (selectEl.dataset.placeholder || "Pilih opsi");
    state.value.textContent = text;
    state.trigger.classList.toggle("is-placeholder", Boolean(selected && selected.value === "" && selected.index === 0));
    state.trigger.disabled = disabled;
    state.panel.replaceChildren();
    let displayedOptions = 0;
    options.forEach((option, index) => {
      if (isPlaceholderOption(option)) return;
      displayedOptions++;
      const row = document.createElement("button");
      row.id = `${state.panel.id}-option-${index}`;
      row.type = "button";
      row.className = "select-option";
      row.setAttribute("role", "option");
      row.setAttribute("aria-selected", String(option.selected));
      row.dataset.optionIndex = String(index);
      row.disabled = disabled || isOptionDisabled(option);

      const label = document.createElement("span");
      label.className = "select-option-label";
      label.style.whiteSpace = "nowrap";
      label.style.overflowWrap = "normal";
      label.style.wordBreak = "normal";
      label.textContent = option.label || option.textContent;
      const check = document.createElementNS("http://www.w3.org/2000/svg", "svg");
      check.classList.add("select-option-check");
      check.setAttribute("viewBox", "0 0 20 20");
      check.setAttribute("aria-hidden", "true");
      const checkPath = document.createElementNS("http://www.w3.org/2000/svg", "path");
      checkPath.setAttribute("d", "m4 10 4 4 8-8");
      check.append(checkPath);
      row.append(label, check);
      row.addEventListener("pointermove", () => {
        if (!row.disabled) state.setActive(index);
      });
      row.addEventListener("click", () => state.choose(index));
      state.panel.append(row);
    });
    if (!displayedOptions) {
      const empty = document.createElement("span");
      empty.className = "select-empty";
      empty.textContent = "Tidak ada pilihan";
      state.panel.append(empty);
    }
    labelState.forEach(({label}) => { label.htmlFor = controlId; });
    if (!error.hidden) state.trigger.setAttribute("aria-describedby", error.id);
    if (!state.panel.hidden) state.setActive(state.activeIndex);
  };

  state.onInvalid = event => {
    event.preventDefault();
    state.validationAttempted = true;
    state.sync();
    if (state.mode === "segmented") state.radioButtons[0]?.focus();
    else state.trigger.focus();
  };
  state.onReset = () => setTimeout(() => {
    if (selectStates.has(selectEl)) {
      state.validationAttempted = false;
      state.sync();
    }
  }, 0);
  state.observer = new MutationObserver(() => state.sync());
  state.observer.observe(selectEl, {
    attributes: true,
    attributeFilter: ["disabled", "required", "aria-label", "placeholder", "selected", "label", "value"],
    characterData: true,
    childList: true,
    subtree: true
  });

  selectEl.addEventListener("change", state.sync);
  selectEl.addEventListener("invalid", state.onInvalid);
  if (state.form) state.form.addEventListener("reset", state.onReset);
  Object.defineProperty(selectEl, "value", {
    configurable: true,
    enumerable: nativeSelectValue.enumerable,
    get() { return nativeSelectValue.get.call(this); },
    set(value) {
      nativeSelectValue.set.call(this, value);
      state.scheduleSync();
    }
  });

  state.cleanup = () => {
    state.close(false);
    state.observer.disconnect();
    selectEl.removeEventListener("change", state.sync);
    selectEl.removeEventListener("invalid", state.onInvalid);
    if (state.form) state.form.removeEventListener("reset", state.onReset);
    if (original.value) Object.defineProperty(selectEl, "value", original.value);
    else delete selectEl.value;
    if (!original.hasHiddenClass) selectEl.classList.remove("select-native-hidden");
    if (original.ariaHidden === null) selectEl.removeAttribute("aria-hidden");
    else selectEl.setAttribute("aria-hidden", original.ariaHidden);
    if (original.role === null) selectEl.removeAttribute("role");
    else selectEl.setAttribute("role", original.role);
    if (original.tabIndex === null) selectEl.removeAttribute("tabindex");
    else selectEl.setAttribute("tabindex", original.tabIndex);
    labelState.forEach(({label, htmlFor, id: originalId}) => {
      label.htmlFor = htmlFor;
      if (!originalId) label.removeAttribute("id");
    });
    if (widget.parentNode) widget.replaceWith(selectEl);
    else if (selectEl.parentNode === nativeSource) nativeSource.removeChild(selectEl);
    selectStates.delete(selectEl);
  };

  state.sync();
}

function isOptionDisabled(option) {
  return Boolean(option && (option.disabled || (option.parentElement instanceof HTMLOptGroupElement && option.parentElement.disabled)));
}

function isPlaceholderOption(option) {
  return isOptionDisabled(option) && option.value === "";
}

function selectValidationMessage(selectEl, labelElement) {
  const label = labelElement
    ? labelElement.textContent.trim()
    : selectEl.getAttribute("aria-label");
  return label ? `${label}: wajib dipilih.` : "Pilih opsi yang valid.";
}

function isYesNoSelect(selectEl) {
  if (selectEl.options.length !== 2) return false;
  const values = Array.from(selectEl.options, option => option.value.toLowerCase());
  return values.includes("ya") && values.includes("tidak");
}

function handleDropdownKeydown(event) {
  const state = selectStates.get(event.currentTarget.closest(".select-widget").querySelector("select"));
  if (!state) return;
  if (event.key === "Tab") {
    state.close(false);
    return;
  }
  if (event.key === "Escape") {
    event.preventDefault();
    state.close(true);
    return;
  }
  if (event.key === "ArrowDown" || event.key === "ArrowUp") {
    event.preventDefault();
    if (state.panel.hidden) state.open();
    else moveActiveOption(state, event.key === "ArrowDown" ? 1 : -1);
    return;
  }
  if (event.key === "Home" || event.key === "End") {
    if (!state.panel.hidden) {
      event.preventDefault();
      const options = Array.from(state.panel.querySelectorAll('[role="option"]:not(:disabled)'));
      if (options.length) state.setActive(Number((event.key === "Home" ? options[0] : options[options.length - 1]).dataset.optionIndex));
    }
    return;
  }
  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    if (state.panel.hidden) state.open();
    else if (state.activeIndex >= 0) state.choose(state.activeIndex);
  }
}

function moveActiveOption(state, direction) {
  const options = Array.from(state.panel.querySelectorAll('[role="option"]:not(:disabled)'));
  if (!options.length) return;
  const current = options.findIndex(option => Number(option.dataset.optionIndex) === state.activeIndex);
  const next = Math.max(0, Math.min(options.length - 1, current + direction));
  state.setActive(Number(options[next].dataset.optionIndex));
}

function visitSelects(node, callback) {
  if (!(node instanceof Element)) return;
  if (node.matches("select")) callback(node);
  node.querySelectorAll("select").forEach(callback);
}

document.addEventListener("pointerdown", event => {
  if (openSelectState &&
      !openSelectState.widget.contains(event.target) &&
      !openSelectState.panel.contains(event.target)) {
    openSelectState.close(false);
  }
}, true);
window.addEventListener("resize", () => openSelectState?.positionPanel());
window.addEventListener("scroll", () => openSelectState?.positionPanel(), true);

const selectContainerObserver = new MutationObserver(records => {
  records.forEach(record => {
    record.removedNodes.forEach(node => {
      if (node.isConnected) return;
      visitSelects(node, selectEl => {
        const state = selectStates.get(selectEl);
        if (state) state.cleanup();
      });
    });
    record.addedNodes.forEach(node => visitSelects(node, enhanceSelect));
  });
});
selectContainerObserver.observe(document.body, {childList: true, subtree: true});
document.body.querySelectorAll("select").forEach(enhanceSelect);
