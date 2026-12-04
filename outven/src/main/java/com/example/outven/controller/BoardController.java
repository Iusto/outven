package com.example.outven.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StopWatch;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.outven.dto.CommentPageInfo;
import com.example.outven.dto.PageInfo;
import com.example.outven.entity.Board;
import com.example.outven.entity.BoardCategories;
import com.example.outven.entity.Board_comment;
import com.example.outven.service.security.MemberPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.example.outven.service.BoardService;
import com.example.outven.service.FileService;

@Controller
@RequestMapping("/board") // 🔥 여기 추가: board 전용 경로
public class BoardController {

    @Autowired
    private BoardService boardService;

    @Autowired
    private FileService fileService;

    private static final Map<String, String> CATEGORIES = Map.of(
            "reporter_news_BoardList", "리포터뉴스", "tipBoardList", "팁 & 공략 게시판",
            "patchBoardList", "패치 & 정보 게시판", "positionBoardList", "포지션 게시판",
            "recommend_BoardList", "추천 게시판", "freeBoardList", "자유 게시판",
            "accidentBoardList", "사건 & 사고 게시판", "suggest_report_BoardList", "사이트 건의 / 제보",
            "imageBoardList", "이미지게시판");

    private String mapTypeToCategory(String type) {
        String category = CATEGORIES.get(type);
        if (category == null) throw new IllegalArgumentException("존재하지 않는 게시판입니다.");
        return category;
    }

    private String boardType(String category) {
        String canonical = BoardCategories.canonical(category);
        return CATEGORIES.entrySet().stream().filter(e -> e.getValue().equals(canonical))
                .map(Map.Entry::getKey).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 게시판입니다."));
    }

    private List<String> getCategoryOptions(String boardCategory) {
        return switch (BoardCategories.canonical(boardCategory)) {
            case "사건 & 사고 게시판" -> List.of("욕설", "잠수", "게임방해", "헬퍼", "오토");
            case "리포터뉴스" -> List.of("국내", "해외", "대회소식");
            case "팁 & 공략 게시판" -> List.of("공략", "팁", "정보");
            case "패치 & 정보 게시판" -> List.of("패치", "공지", "기타");
            case "포지션 게시판" -> List.of("탑", "정글", "미드", "원딜", "서폿");
            case "사이트 건의 / 제보" -> List.of("건의", "제보");
            case "이미지게시판" -> List.of("일반", "습작", "기타");
            default -> null;
        };
    }

    // 🔹 게시판 목록 조회
    @GetMapping("/{type}")
    public String boardListWithType(@PathVariable("type") String type,
                                    @RequestParam(name = "page", defaultValue = "0") int page,
                                    @RequestParam(name = "detail_category", required = false) String detail_category,
                                    @RequestParam(name = "name", required = false) String name,
                                    @RequestParam(name = "keyword", required = false) String keyword,
                                    Model model) {

        String boardCategory = mapTypeToCategory(type);

        Pageable pageable = PageRequest.of(page, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Board> boardPage;

        if ("추천 게시판".equals(boardCategory)) {
            boardPage = boardService.getRecommendedBoards(10, pageable);
        } else if (keyword != null && !keyword.isEmpty() && name != null) {
            switch (name) {
                case "subject" -> boardPage = boardService.searchByTitleAndCategory(keyword, boardCategory, pageable);
                case "content" -> boardPage = boardService.searchByContentAndCategory(keyword, boardCategory, pageable);
                case "nicname" -> boardPage = boardService.searchByNickNameAndCategory(keyword, boardCategory, pageable);
                case "category" -> boardPage = boardService.searchByMemberIdAndCategory(keyword, boardCategory, pageable);
                case "subjcont" -> boardPage = boardService.searchByTitleOrContentAndCategory(keyword, boardCategory, pageable);
                default -> boardPage = boardService.getBoardListByCategory(boardCategory, pageable);
            }
        } else if (detail_category != null && !detail_category.isEmpty()) {
            boardPage = boardService.getBoardsByCategoryAndDetail(boardCategory, detail_category, pageable);
            model.addAttribute("detail_category", detail_category);
        } else {
            boardPage = boardService.getBoardListByCategory(boardCategory, pageable);
        }

        List<String> categoryOptions = getCategoryOptions(boardCategory);

        int totalPages = boardPage.getTotalPages();
        int currentPage = boardPage.getNumber();
        int startPage = Math.max(currentPage - 2, 0);
        int endPage = Math.min(currentPage + 2, totalPages - 1);

        List<Integer> pageNumbers = new ArrayList<>();
        for (int i = startPage; i <= endPage; i++) {
            pageNumbers.add(i);
        }

        PageInfo pageInfo = new PageInfo(currentPage, totalPages, pageNumbers);

        model.addAttribute("boardPage", boardPage);
        model.addAttribute("boardType", type);
        model.addAttribute("pageInfo", pageInfo);
        model.addAttribute("category", boardCategory);
        model.addAttribute("detail_category", detail_category);
        model.addAttribute("keyword", keyword);
        model.addAttribute("name", name);
        model.addAttribute("categoryOptions", categoryOptions);

        if ("이미지게시판".equals(boardCategory)) {
            return "board/imageBoardList";
        } else {
            return "board/BoardList";
        }
    }

    // 🔹 게시글 상세 보기
    @GetMapping("/view")
    public String boardView(Model model, @RequestParam("board_num") int board_num,
                             @RequestParam(name = "page", defaultValue = "0") int page,
                             @RequestParam(name = "comPg", defaultValue = "1") int comPg,
                             @AuthenticationPrincipal MemberPrincipal member) {
        boardService.updateHit(board_num);
        Board board = boardService.boardView(board_num);
        model.addAttribute("board", board);
        model.addAttribute("boardType", boardType(board.getBoardCategory()));
        boolean isMemId = member != null && member.getMemberId().equals(board.getMemberId());

        Pageable commentPageable = PageRequest.of(comPg - 1, 10, Sort.by(Sort.Direction.DESC, "commentLogtime"));
        Page<Board_comment> commentPage = boardService.getCommentList(board_num, commentPageable);

        List<Integer> commentPageList = new ArrayList<>();
        int totalCommentPages = commentPage.getTotalPages();
        int currentCommentPage = commentPage.getNumber() + 1;
        int commentStartPage = Math.max(currentCommentPage - 2, 1);
        int commentEndPage = Math.min(currentCommentPage + 2, totalCommentPages);

        for (int i = commentStartPage; i <= commentEndPage; i++) {
            commentPageList.add(i);
        }

        CommentPageInfo commentPageInfo = new CommentPageInfo(currentCommentPage, totalCommentPages, commentPageList);

        model.addAttribute("commentList", commentPage.getContent());
        model.addAttribute("commentPageInfo", commentPageInfo);
        model.addAttribute("listExist", !commentPage.isEmpty());
        model.addAttribute("page", page);
        model.addAttribute("board_num", board_num);
        model.addAttribute("isMemId", isMemId);
        model.addAttribute("category", board.getBoardCategory());

        return "board/BoardView";
    }

    @GetMapping("/writeForm")
    public String boardWriteForm(@RequestParam String category, Model model) {
        boardType(category);
        model.addAttribute("category", category);
        model.addAttribute("categoryOptions", getCategoryOptions(category));
        return "board/BoardWriteForm";
    }

    @PostMapping({"/write", "/imageBoardWrite"})
    public String boardWrite(@RequestParam(required = false) MultipartFile img,
                             @RequestParam(defaultValue = "") String detail_category, @RequestParam String board_title,
                             @RequestParam String board_content, @RequestParam(defaultValue = "이미지게시판") String board_category,
                             @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        boardType(board_category);
        Board board = new Board();
        board.setBoardCategory(BoardCategories.canonical(board_category));
        board.setMemberId(member.getMemberId());
        board.setNickName(member.getNickName());
        board.setDetailCategory(detail_category);
        board.setBoardTitle(board_title);
        board.setBoardContent(board_content);
        board.setCreatedAt(LocalDateTime.now());
        if (img != null && !img.isEmpty()) {
            board.setBoardImg(fileService.storeFile(img));
        }
        boardService.saveBoard(board);
        return redirectToBoard(board, redirect);
    }

    @PostMapping({"/delete", "/imageBoardDelete"})
    public String boardDelete(@RequestParam int board_num, @AuthenticationPrincipal MemberPrincipal member) {
        Board board = ownedBoard(board_num, member);
        if (!boardService.deleteBoard(board_num)) throw new IllegalStateException("게시글을 삭제하지 못했습니다.");
        return "redirect:/board/" + boardType(board.getBoardCategory());
    }

    @GetMapping("/modifyForm")
    public String boardModifyForm(@RequestParam int board_num, Model model, @AuthenticationPrincipal MemberPrincipal member) {
        Board board = ownedBoard(board_num, member);
        model.addAttribute("board", board);
        model.addAttribute("categoryOptions", getCategoryOptions(board.getBoardCategory()));
        return "board/BoardModifyForm";
    }

    @PostMapping({"/modify", "/imageBoardModify"})
    public String boardModify(@RequestParam int board_num,
                              @RequestParam String board_title, @RequestParam String board_content,
                              @RequestParam(required = false) String detail_category, @RequestParam(required = false) MultipartFile img,
                              @RequestParam(required = false) MultipartFile img2,
                              @AuthenticationPrincipal MemberPrincipal member, RedirectAttributes redirect) {
        Board board = ownedBoard(board_num, member);
        board.setBoardTitle(board_title);
        board.setBoardContent(board_content);
        if (detail_category != null) board.setDetailCategory(detail_category);
        board.setUpdatedAt(LocalDateTime.now());
        MultipartFile replacement = img == null || img.isEmpty() ? img2 : img;
        if (replacement != null && !replacement.isEmpty()) {
            board.setBoardImg(fileService.storeFile(replacement));
        }
        boardService.saveBoard(board);
        return redirectToBoard(board, redirect);
    }

    private Board ownedBoard(int id, MemberPrincipal member) {
        Board board = boardService.boardView(id);
        if (!member.getMemberId().equals(board.getMemberId())) {
            throw new AccessDeniedException("본인의 글만 변경할 수 있습니다.");
        }
        return board;
    }

    private String redirectToBoard(Board board, RedirectAttributes redirect) {
        redirect.addAttribute("board_num", board.getBoardNum());
        redirect.addAttribute("category", board.getBoardCategory());
        return "redirect:/board/view";
    }

    @GetMapping("/popular")
    public ResponseEntity<List<Board>> getPopularBoards() {
        StopWatch sw = new StopWatch();
        sw.start();

        List<Board> boards = boardService.getPopularBoards();

        sw.stop();
        System.out.println("⏱ 응답 시간: " + sw.getTotalTimeMillis() + "ms");
        return ResponseEntity.ok(boards);
    }

}
