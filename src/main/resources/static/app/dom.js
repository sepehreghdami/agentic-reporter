// Builds elements. Texts always go in as text, so no name and no answer can bring HTML into the page.

export function el(tag, { onclick, ...attributes } = {}, ...children) {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(attributes)) {
        if (value !== undefined && value !== null && value !== false) {
            element.setAttribute(name === 'cls' ? 'class' : name, value === true ? '' : value);
        }
    }
    if (onclick) {
        element.addEventListener('click', onclick);
    }
    element.append(...children.filter(child => child !== undefined && child !== null));
    return element;
}
