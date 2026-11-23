package com.baselet.gui.command;

import java.util.List;
import java.util.Vector;
import java.util.concurrent.CopyOnWriteArrayList;

import com.baselet.diagram.CurrentDiagram;
import com.baselet.diagram.DiagramHandler;
import com.baselet.gui.CurrentGui;

public class Controller {
	private Vector<Command> commands;
	private final DiagramHandler handler;
	private int _cursor;
	/** easy-uml: 명령이 실행·되돌리기·다시 하기된 뒤 부를 함수들(캔버스 편집을 코드에 적기 위함). */
	private final List<Runnable> commandListeners = new CopyOnWriteArrayList<Runnable>();

	public Controller(DiagramHandler handler) {
		commands = new Vector<Command>();
		_cursor = -1;
		this.handler = handler;
	}

	public void executeCommand(Command newCommand) {
		// Remove future commands
		for (int i = commands.size() - 1; i > _cursor; i--) {
			commands.removeElementAt(i);
		}
		commands.add(newCommand);
		newCommand.execute(handler);

		if (commands.size() >= 2) {
			Command c_n, c_nMinus1;
			c_n = commands.elementAt(commands.size() - 1);
			c_nMinus1 = commands.elementAt(commands.size() - 2);

			if (c_n.isMergeableTo(c_nMinus1)) {
				commands.removeElement(c_n);
				commands.removeElement(c_nMinus1);
				Command c = c_n.mergeTo(c_nMinus1);
				commands.add(c);
			}
		}
		_cursor = commands.size() - 1;

		if (newCommand.isChangingDiagram()) {
			handler.setChanged(true);
		}
		notifyCommandListeners();

		CurrentGui.getInstance().getGui().updateGrayedOutMenuItems(handler);
	}

	public void undo() {
		if (isUndoable()) {
			Command c = commands.elementAt(_cursor);
			c.undo(handler);
			_cursor--;
			if (c.isChangingDiagram()) {
				handler.setChanged(true);
			}
			notifyCommandListeners();
		}
		CurrentGui.getInstance().getGui().updateGrayedOutMenuItems(CurrentDiagram.getInstance().getDiagramHandler());
	}

	public void redo() {
		if (isRedoable()) {
			Command c = commands.elementAt(_cursor + 1);
			c.redo(handler);
			_cursor++;
			if (c.isChangingDiagram()) {
				handler.setChanged(true);
			}
			notifyCommandListeners();
		}
		CurrentGui.getInstance().getGui().updateGrayedOutMenuItems(CurrentDiagram.getInstance().getDiagramHandler());
	}

	public boolean isEmpty() {
		return commands.isEmpty();
	}

	public boolean isUndoable() {
		return _cursor >= 0;
	}

	public boolean isRedoable() {
		return _cursor < commands.size() - 1;
	}

	public void clear() {
		commands = new Vector<Command>();
		_cursor = -1;
	}

	/**
	 * easy-uml: 명령을 실행·되돌리기·다시 하기한 뒤 listener를 부른다(같은 스레드, 명령 실행 직후).
	 * Requires: listener != null
	 * Effects: listener를 목록에 더한다.
	 */
	public void addCommandListener(Runnable listener) {
		if (listener == null) {
			throw new IllegalArgumentException("listener가 필요하다");
		}
		commandListeners.add(listener);
	}

	/** easy-uml: addCommandListener로 더한 listener를 뺀다. */
	public void removeCommandListener(Runnable listener) {
		commandListeners.remove(listener);
	}

	private void notifyCommandListeners() {
		for (Runnable listener : commandListeners) {
			listener.run();
		}
	}
}
