package dev.fnc314.aijobtracker.frontend.core.widgets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_cd_commit
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_cd_delete
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_cd_reorder
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_default_label
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_label_note
import dev.fnc314.aijobtracker.frontend.core_widgets.generated.resources.notes_placeholder_add
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.random.Random

private var nextId = 0L
private fun generateNoteId(): String = "note_${++nextId}_${Random.nextLong()}"

/** Editable note row entry keyed by a stable identifier for drag-to-reorder support. */
private data class NoteItem(
  /** Stable unique identifier used to key the note row across reorders. */
  internal val id: String = generateNoteId(),
  /** Current editable text content of the note item. */
  internal val text: String = "",
)

/**
 * Interactive list-based notes widget supporting adding, editing, reordering, and deleting notes.
 *
 * Supports drag-to-reorder, keyboard shortcuts (Enter to commit and insert a new note, Backspace on empty to delete),
 * and automatic trailing-empty item creation for rapid entry.
 *
 * @param onNotesChanged Callback invoked with the updated list of non-empty notes whenever content changes.
 * @param modifier Layout modifier applied to the outer container.
 * @param initialNotes Seed collection of existing notes strings.
 * @param label Optional section header label overriding the default "Notes" string.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun NotesWidget(
  onNotesChanged: (ImmutableList<String>) -> Unit,
  modifier: Modifier = Modifier,
  initialNotes: ImmutableList<String> = persistentListOf(),
  label: String? = null,
) {
  val items = remember {
    mutableStateListOf<NoteItem>().apply {
      initialNotes.forEach { add(NoteItem(text = it)) }
      add(NoteItem(text = ""))
    }
  }

  val headerLabel = label ?: stringResource(Res.string.notes_default_label)

  var focusNewItemId by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(initialNotes) {
    val currentFilled = items.map { it.text.trim() }.filter { it.isNotEmpty() }
    if (currentFilled != initialNotes) {
      items.clear()
      initialNotes.forEach { items.add(NoteItem(text = it)) }
      items.add(NoteItem(text = ""))
    }
  }

  val notifyNotesChanged: () -> Unit = {
    val filled = items.map { it.text.trim() }.filter { it.isNotEmpty() }.toImmutableList()
    onNotesChanged(filled)
  }

  val ensureTrailingEmpty: () -> Unit = {
    if (items.isEmpty() || items.last().text.isNotEmpty()) {
      items.add(NoteItem(text = ""))
    }
  }

  val addNewNoteAndFocus: () -> Unit = {
    ensureTrailingEmpty()
    focusNewItemId = items.last().id
  }

  val commitDrafting: (Int) -> Unit = { index ->
    if (items[index].text.isNotBlank()) {
      if (index == items.lastIndex) {
        val newItem = NoteItem(text = "")
        items.add(newItem)
        focusNewItemId = newItem.id
      } else {
        addNewNoteAndFocus()
      }
      notifyNotesChanged()
    }
  }

  var draggingIndex by remember { mutableStateOf<Int?>(null) }
  var draggingItemYOffset by remember { mutableFloatStateOf(0f) }
  val itemHeights = remember { mutableStateMapOf<Int, Int>() }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    if (headerLabel.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = headerLabel,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
          onClick = { addNewNoteAndFocus() },
          modifier = Modifier.semantics { contentDescription = headerLabel },
        ) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = headerLabel,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    items.forEachIndexed { index, item ->
      key(item.id) {
        val isDrafting = index == items.lastIndex
        val requestFocusOnMount = item.id == focusNewItemId
        val isDragging = draggingIndex == index

        val elevation by animateDpAsState(
          targetValue = if (isDragging) {
            MaterialTheme.componentSizes.elevationDraggingCard
          } else {
            MaterialTheme.spacing.none
          },
          label = "dragElevation",
        )
        val scale by animateFloatAsState(
          targetValue = if (isDragging) {
            1.03f
          } else {
            1f
          },
          label = "dragScale",
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
              itemHeights[index] = coordinates.size.height
            }
            .zIndex(
              if (isDragging) {
                10f
              } else {
                0f
              },
            )
            .graphicsLayer {
              translationY = if (isDragging) {
                draggingItemYOffset
              } else {
                0f
              }
              scaleX = scale
              scaleY = scale
              shadowElevation = elevation.toPx()
            },
        ) {
          NoteRow(
            item = item,
            index = index,
            totalItems = items.size,
            isDrafting = isDrafting,
            isDragging = isDragging,
            requestFocus = requestFocusOnMount,
            onFocusRequested = {
              if (focusNewItemId == item.id) {
                focusNewItemId = null
              }
            },
            canReorder = index < items.lastIndex,
            onTextChange = { newText ->
              items[index] = items[index].copy(text = newText)
              notifyNotesChanged()
            },
            onCommit = {
              commitDrafting(index)
            },
            onDelete = {
              items.removeAt(index)
              ensureTrailingEmpty()
              notifyNotesChanged()
            },
            onDragStart = {
              draggingIndex = index
              draggingItemYOffset = 0f
            },
            onDrag = { dragDelta ->
              draggingItemYOffset += dragDelta
              val currentDragging = draggingIndex ?: return@NoteRow
              val currentHeight = (itemHeights[currentDragging] ?: 0).toFloat()
              val stepThreshold = if (currentHeight > 0) {
                currentHeight * 0.7f
              } else {
                50f
              }

              if (draggingItemYOffset > stepThreshold && currentDragging < items.lastIndex - 1) {
                // Swap down
                val target = currentDragging + 1
                val temp = items[currentDragging]
                items[currentDragging] = items[target]
                items[target] = temp
                draggingIndex = target
                draggingItemYOffset -= (itemHeights[target] ?: currentHeight.roundToInt()).toFloat()
                notifyNotesChanged()
              } else if (draggingItemYOffset < -stepThreshold && currentDragging > 0) {
                // Swap up
                val target = currentDragging - 1
                val temp = items[currentDragging]
                items[currentDragging] = items[target]
                items[target] = temp
                draggingIndex = target
                draggingItemYOffset += (itemHeights[target] ?: currentHeight.roundToInt()).toFloat()
                notifyNotesChanged()
              }
            },
            onDragEnd = {
              draggingIndex = null
              draggingItemYOffset = 0f
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteRow(
  item: NoteItem,
  index: Int,
  totalItems: Int,
  isDrafting: Boolean,
  isDragging: Boolean,
  requestFocus: Boolean,
  onFocusRequested: () -> Unit,
  canReorder: Boolean,
  onTextChange: (String) -> Unit,
  onCommit: () -> Unit,
  onDelete: () -> Unit,
  onDragStart: () -> Unit,
  onDrag: (Float) -> Unit,
  onDragEnd: () -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  var isVisible by remember { mutableStateOf(true) }
  val focusRequester = remember { FocusRequester() }
  val currentOnFocusRequested by rememberUpdatedState(onFocusRequested)
  val currentOnDelete by rememberUpdatedState(onDelete)

  LaunchedEffect(requestFocus) {
    if (requestFocus) {
      var attempts = 0
      while (attempts < 10) {
        try {
          focusRequester.requestFocus()
          break
        } catch (_: Exception) {
          delay(30)
          attempts++
        }
      }
      currentOnFocusRequested()
    }
  }

  val dismissState = rememberSwipeToDismissBoxState()

  LaunchedEffect(dismissState.targetValue) {
    if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
      isVisible = false
    }
  }

  AnimatedVisibility(
    visible = isVisible,
    exit = shrinkVertically(
      animationSpec = tween(durationMillis = 250),
      shrinkTowards = Alignment.Top,
    ) + fadeOut(animationSpec = tween(durationMillis = 200)),
  ) {
    SwipeToDismissBox(
      state = dismissState,
      enableDismissFromStartToEnd = !isDrafting && !isDragging,
      enableDismissFromEndToStart = !isDrafting && !isDragging,
      backgroundContent = {
        val color = when (dismissState.targetValue) {
          SwipeToDismissBoxValue.Settled -> Color.Transparent
          else -> MaterialTheme.colorScheme.errorContainer
        }
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(color, shape = MaterialTheme.shapes.small)
            .padding(horizontal = MaterialTheme.spacing.medium),
          contentAlignment = Alignment.CenterEnd,
        ) {
          Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = stringResource(Res.string.notes_cd_delete, index + 1),
            tint = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      },
      content = {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.small,
          tonalElevation = if (isDragging) {
            MaterialTheme.componentSizes.elevationDraggingTonal
          } else {
            MaterialTheme.spacing.none
          },
          shadowElevation = if (isDragging) {
            MaterialTheme.componentSizes.elevationDraggingShadow
          } else {
            MaterialTheme.spacing.none
          },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = item.text,
              onValueChange = onTextChange,
              modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                  isFocused = focusState.isFocused
                }
                .onPreviewKeyEvent { keyEvent ->
                  if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Enter &&
                    !keyEvent.isShiftPressed
                  ) {
                    onCommit()
                    true
                  } else {
                    false
                  }
                },
              label = {
                val labelText = if (isDrafting && item.text.isEmpty()) {
                  stringResource(Res.string.notes_placeholder_add)
                } else {
                  stringResource(Res.string.notes_label_note, index + 1)
                }
                Text(labelText)
              },
              singleLine = !isFocused,
              maxLines = if (isFocused) {
                Int.MAX_VALUE
              } else {
                1
              },
              trailingIcon = {
                if (isDrafting || isFocused) {
                  IconButton(onClick = onCommit) {
                    Icon(
                      imageVector = Icons.Default.Add,
                      contentDescription = stringResource(Res.string.notes_cd_commit, index + 1),
                    )
                  }
                }
              },
              keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(
                onDone = { onCommit() },
              ),
            )

            if (canReorder && !isDrafting) {
              val nextIndex = (index + 2).coerceAtMost(totalItems)
              val reorderDescription: String = stringResource(
                Res.string.notes_cd_reorder,
                index + 1,
                nextIndex,
              )
              Box(
                modifier = Modifier
                  .padding(horizontal = MaterialTheme.spacing.subSmall)
                  .size(MaterialTheme.componentSizes.iconButtonSize)
                  .semantics {
                    contentDescription = reorderDescription
                  }
                  .pointerInput(Unit) {
                    detectDragGestures(
                      onDragStart = { onDragStart() },
                      onDragEnd = { onDragEnd() },
                      onDragCancel = { onDragEnd() },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.y)
                      },
                    )
                  },
                contentAlignment = Alignment.Center,
              ) {
                val indicatorColor = if (isDragging) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                  text = "⠿",
                  style = MaterialTheme.typography.titleMedium,
                  color = indicatorColor,
                )
              }
            }
          }
        }
      },
    )
  }

  LaunchedEffect(isVisible) {
    if (!isVisible) {
      delay(260)
      currentOnDelete()
    }
  }
}
