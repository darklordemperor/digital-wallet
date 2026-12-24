# Accessible autocomplete and keyboard input

**English** · [ภาษาไทย](../../th/concepts/combobox.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Responsive design and accessibility

## How can Mali choose a recipient without a mouse?

The recipient search keeps keyboard focus in the input while indicating which result is active. It associates the input with a list and gives each option an ID. Keyboard handling and accessibility attributes need to describe the same highlighted result.

```mermaid
flowchart TD
    N0["Input focus"] --> N1["Arrow keys"] --> N2["Active result ID"]
    N2 --> N3["Screen reader context"]
    N2 --> N4["Enter"] --> N5["Emit selection"]
    N6["Escape"] --> N7["Dismiss list"]
```

## How the wallet implements it

[recipient-autocomplete.component.ts · L38–47](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L38-L47)

```typescript
[id]="inputId"
type="text"
role="combobox"
autocomplete="off"
aria-autocomplete="list"
[attr.aria-expanded]="open()"
[attr.aria-controls]="listId"
[attr.aria-activedescendant]="activeId()"
[formControl]="query"
(keydown)="onKeydown($event)"
```

The combobox reports whether it is expanded and which list it controls. The active descendant points to the highlighted option. The [list template](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L91-L105) assigns matching IDs and marks the selected position.

[recipient-autocomplete.component.ts · L178–189](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L178-L189)

```typescript
    case 'Enter':
      if (this.open() && this.active() >= 0) {
        event.preventDefault();
        this.choose(this.items()[this.active()]);
      }
      break;
    case 'Escape':
      this.dismissed.set(true);
      this.active.set(-1);
      break;
  }
}
```

Enter chooses only when the list is open and there is a highlighted result. Escape hides the list and clears the active position. The [arrow handlers](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L162-L177) move through the available options.

## What to check

Try typing a search, pressing Down and then Enter. Repeat with Escape. Check that a new query resets the highlight and that focus stays predictable. Automated [axe checks](accessibility-tests.md) cover only part of this behavior.

---

Previous · [Template control flow and loading states](template-control-flow.md) · Next · [Spring Boot startup and component scanning](spring-boot.md)
